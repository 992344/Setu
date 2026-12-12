package com.setu.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.setu.domain.AppUser;
import com.setu.repo.PartInfoRepository;
import com.setu.web.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.time.LocalDate;
import java.util.*;

/**
 * The AI assistant. Gemini decides which tool to call; the tools run here against the database with
 * the logged-in user's permissions, so the model can only see and change what that user may.
 * The client keeps the opaque Gemini "history" and sends it back each turn.
 */
@Service
public class ChatService {
    private static final Logger log = LoggerFactory.getLogger(ChatService.class);
    private static final int MAX_TOOL_ROUNDS = 6;
    private static final int MAX_HISTORY = 40;

    private final VoterService voters;
    private final PartInfoRepository parts;
    private final ObjectMapper json;
    private final RestClient http;
    private final String apiKey;
    private final List<String> models;
    private final String leaderName;

    public ChatService(VoterService voters, PartInfoRepository parts, ObjectMapper json,
                       @Value("${setu.gemini.api-key:}") String apiKey,
                       @Value("${setu.gemini.model}") String model,
                       @Value("${setu.gemini.fallback-model}") String fallback,
                       @Value("${setu.gemini.second-fallback-model:gemini-flash-lite-latest}") String fallback2,
                       @Value("${setu.leader-name}") String leaderName,
                       @Value("${setu.gemini.base-url:https://generativelanguage.googleapis.com/v1beta}") String baseUrl) {
        this.voters = voters;
        this.parts = parts;
        this.json = json;
        this.apiKey = apiKey;
        this.models = new java.util.concurrent.CopyOnWriteArrayList<>(new LinkedHashSet<>(
                java.util.stream.Stream.of(model, fallback, fallback2).filter(m -> m != null && !m.isBlank()).toList()));
        this.leaderName = leaderName;
        var rf = new org.springframework.http.client.SimpleClientHttpRequestFactory();
        rf.setConnectTimeout(15_000);
        rf.setReadTimeout(90_000);
        this.http = RestClient.builder().baseUrl(baseUrl).requestFactory(rf).build();
    }

    public record ChatResult(String reply, JsonNode history, List<Long> changedVoterIds) {}

    public ChatResult chat(AppUser user, String message, JsonNode history) {
        if (apiKey.isBlank()) throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "GEMINI_API_KEY is not set on the server");
        ArrayNode contents = history != null && history.isArray() ? (ArrayNode) history.deepCopy() : json.createArrayNode();
        contents.add(userText(message));
        List<Long> changed = new ArrayList<>();

        for (int round = 0; round <= MAX_TOOL_ROUNDS; round++) {
            JsonNode resp = call(request(user, contents));
            JsonNode content = resp.path("candidates").path(0).path("content");
            if (content.isMissingNode() || !content.has("parts")) {
                String reason = resp.path("candidates").path(0).path("finishReason").asText("");
                String text = reason.isBlank() ? "माफ करा, उत्तर मिळालं नाही. पुन्हा विचारा." : "माफ करा, उत्तर देता आलं नाही (" + reason + ").";
                return new ChatResult(text, trim(contents), changed);
            }
            ObjectNode modelTurn = content.deepCopy();
            modelTurn.put("role", "model");
            contents.add(modelTurn);

            List<JsonNode> calls = new ArrayList<>();
            StringBuilder text = new StringBuilder();
            for (JsonNode p : modelTurn.path("parts")) {
                if (p.has("functionCall")) calls.add(p.get("functionCall"));
                else if (p.has("text") && !p.path("thought").asBoolean(false)) text.append(p.get("text").asText());
            }
            if (calls.isEmpty()) return new ChatResult(text.toString().trim(), trim(contents), changed);

            ObjectNode toolTurn = json.createObjectNode().put("role", "user");
            ArrayNode parts = toolTurn.putArray("parts");
            for (JsonNode fc : calls) {
                String name = fc.path("name").asText();
                JsonNode args = fc.path("args");
                Object result;
                try {
                    result = runTool(user, name, args, changed);
                } catch (ApiException e) {
                    result = Map.of("error", e.getMessage());
                } catch (Exception e) {
                    log.warn("Tool {} failed", name, e);
                    result = Map.of("error", "Tool failed: " + e.getMessage());
                }
                ObjectNode fr = parts.addObject().putObject("functionResponse");
                fr.put("name", name);
                if (fc.has("id")) fr.put("id", fc.get("id").asText());
                fr.putObject("response").set("result", json.valueToTree(result));
            }
            contents.add(toolTurn);
        }
        return new ChatResult("माफ करा, हे काम खूप मोठं झालं. प्रश्न थोडा सोपा करून विचारा.", trim(contents), changed);
    }

    // ------------------------------------------------------------------ tools

    private Object runTool(AppUser user, String name, JsonNode a, List<Long> changed) {
        return switch (name) {
            case "search_voters" -> {
                var page = voters.search(user, filter(a), 0, Math.min(a.path("limit").asInt(15), 50));
                Map<String, Object> out = new LinkedHashMap<>();
                out.put("total_matches", page.getTotalElements());
                if (page instanceof VoterService.ApproximatePage<?>)
                    out.put("note", "No exact match. These voters have a similarly spelled name (or relative's name), best match first.");
                out.put("voters", page.getContent().stream().map(this::brief).toList());
                yield out;
            }
            case "get_voter" -> voters.get(user, a.path("voter_id").asLong());
            case "get_family" -> voters.family(user, a.path("voter_id").asLong());
            case "get_stats" -> voters.stats(user, a.has("part_no") ? a.get("part_no").asInt() : null);
            case "count_by" -> voters.groupBy(user, a.path("column").asText("surname"), filter(a), a.path("limit").asInt(20));
            case "get_part_info" -> parts.findAll();
            case "update_voter" -> {
                if (!a.path("confirmed").asBoolean(false))
                    yield Map.of("error", "Not saved. Ask the user to confirm first, then call again with confirmed=true.");
                Map<String, Object> ch = new LinkedHashMap<>();
                for (String f : List.of("color", "voted", "important", "mobile", "notes", "work", "workStatus")) {
                    String key = f.equals("workStatus") ? "work_status" : f;
                    if (a.has(key)) ch.put(f, a.get(key).isNull() ? null : a.get(key).asText());
                }
                if (ch.isEmpty()) yield Map.of("error", "Nothing to change");
                long id = a.path("voter_id").asLong();
                VoterView v = voters.update(user, id, ch, "CHAT");
                changed.add(id);
                yield Map.of("saved", true, "voter", brief(v));
            }
            default -> Map.of("error", "Unknown tool " + name);
        };
    }

    private Map<String, Object> brief(VoterView v) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("voter_id", v.id());
        m.put("part", v.partNo());
        m.put("serial", v.serialNo());
        m.put("name", v.name());
        m.put("relation", v.relationType() == null ? null : v.relationType() + ": " + v.relativeName());
        m.put("age", v.age());
        m.put("gender", v.gender());
        m.put("house", v.houseNo());
        m.put("section", v.section());
        m.put("color", v.color());
        m.put("voted", v.voted());
        m.put("mobile", v.mobile());
        m.put("work", v.work() == null ? null : v.work() + " (" + v.workStatus() + ")");
        m.put("family_id", v.familyId());
        return m;
    }

    private static VoterFilter filter(JsonNode a) {
        return new VoterFilter(
                txt(a, "query"), txt(a, "color"), bool(a, "voted"), bool(a, "has_mobile"), txt(a, "work_status"),
                txt(a, "surname"), txt(a, "house_no"), txt(a, "section"), txt(a, "gender"),
                a.has("min_age") ? a.get("min_age").asInt() : null, a.has("max_age") ? a.get("max_age").asInt() : null,
                a.has("part_no") ? a.get("part_no").asInt() : null, bool(a, "important"), null, txt(a, "family_id"));
    }

    private static String txt(JsonNode a, String k) {
        return a.hasNonNull(k) && !a.get(k).asText().isBlank() ? a.get(k).asText() : null;
    }

    private static Boolean bool(JsonNode a, String k) {
        return a.hasNonNull(k) ? a.get(k).asBoolean() : null;
    }

    // ------------------------------------------------------------------ Gemini plumbing

    private ObjectNode request(AppUser user, ArrayNode contents) {
        ObjectNode body = json.createObjectNode();
        body.putObject("systemInstruction").putArray("parts").addObject().put("text", systemPrompt(user));
        body.set("contents", contents);
        body.putArray("tools").addObject().set("functionDeclarations", tools());
        return body;
    }

    private JsonNode call(ObjectNode body) {
        HttpClientErrorException last = null;
        for (String model : List.copyOf(models)) {
            try {
                String raw = http.post()
                        .uri("/models/{m}:generateContent", model)
                        .header("x-goog-api-key", apiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(json.writeValueAsString(body))
                        .retrieve()
                        .body(String.class);
                return json.readTree(raw);
            } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
                throw new ApiException(HttpStatus.BAD_GATEWAY, "AI service sent an unreadable answer");
            } catch (org.springframework.web.client.ResourceAccessException e) {
                log.warn("Gemini not reachable: {}", e.getMessage());
                throw new ApiException(HttpStatus.BAD_GATEWAY, "AI सेवेशी संपर्क झाला नाही. इंटरनेट तपासून पुन्हा प्रयत्न करा.");
            } catch (HttpClientErrorException e) {
                last = e;
                if (e.getStatusCode().value() == 404) {
                    log.warn("Gemini model {} not found, trying next", model);
                    if (models.size() > 1) models.remove(model); // remember for next calls
                    continue;
                }
                if (e.getStatusCode().value() == 429) {
                    // Each model has its own free quota: try the next one before giving up.
                    String b = e.getResponseBodyAsString();
                    log.warn("Gemini model {} hit its free limit: {}", model, b.length() > 600 ? b.substring(0, 600) : b);
                    continue;
                }
                log.warn("Gemini error {}: {}", e.getStatusCode(), e.getResponseBodyAsString());
                throw new ApiException(HttpStatus.BAD_GATEWAY, "AI service error: " + e.getStatusCode().value());
            }
        }
        if (last != null && last.getStatusCode().value() == 429) {
            boolean daily = last.getResponseBodyAsString().contains("PerDay");
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, daily
                    ? "AI ची आजची मोफत मर्यादा संपली आहे. उद्या दुपारी (सुमारे 1:30 नंतर) पुन्हा चालू होईल. तोपर्यंत शोध व याद्या वापरा."
                    : "AI ची मोफत मर्यादा (मिनिटाची) संपली आहे. 1 मिनिटाने पुन्हा विचारा.");
        }
        throw new ApiException(HttpStatus.BAD_GATEWAY, "No Gemini model available: " + (last == null ? "" : last.getMessage()));
    }

    private ObjectNode userText(String message) {
        ObjectNode n = json.createObjectNode().put("role", "user");
        n.putArray("parts").addObject().put("text", message);
        return n;
    }

    /** Keeps the last turns, cutting only at a plain user message so tool calls stay paired. */
    private JsonNode trim(ArrayNode contents) {
        if (contents.size() <= MAX_HISTORY) return contents;
        int start = contents.size() - MAX_HISTORY;
        while (start < contents.size()) {
            JsonNode n = contents.get(start);
            if ("user".equals(n.path("role").asText()) && n.path("parts").path(0).has("text")) break;
            start++;
        }
        ArrayNode out = json.createArrayNode();
        for (int i = start; i < contents.size(); i++) out.add(contents.get(i));
        return out;
    }

    private String systemPrompt(AppUser user) {
        return """
                You are "Setu Sahayak", the assistant inside the voter app of the campaign team of %s.
                You help party workers (karyakarta) with the electoral roll. Today is %s. The user is %s (%s).

                Rules:
                - Answer in Marathi (Devanagari script) unless the user writes in English. Keep answers short and clear.
                - Voter names in the database are in English capital or title case, exactly as printed on the roll.
                  If the user writes a name in Marathi, transliterate it to English before searching (e.g. "दीपक गायकवाड" -> "Deepak Gayakwad"; also try spelling variants such as GAIKWAD/GAYAKWAD).
                - If search_voters returns a "note" saying there was no exact match, the results are similar spellings:
                  say so ("नेमकं नाव सापडलं नाही, जवळचे नावं:") and ask which person is meant before giving details or changing anything.
                - Always use the tools. Never invent voters, numbers, families or addresses.
                - When listing voters show at most 15, each with serial number, name, age and house number, and say how many matched in total.
                - Family questions: find the voter, then call get_family and explain each member's relation (FATHER=वडील, MOTHER=आई, HUSBAND=पती, WIFE=पत्नी, SON=मुलगा, DAUGHTER=मुलगी, BROTHER=भाऊ, SISTER=बहीण, FAMILY_MEMBER=कुटुंबातील सदस्य).
                - Address = house number + section (galli) + village/part from get_part_info.
                - Colours: GREEN = आपला समर्थक, YELLOW = तटस्थ/ठरलेलं नाही, RED = विरोधी. "Missing information" means no mobile number or no colour yet.
                - Changing data (colour, voted, important, mobile, notes, work, work status):
                  1) find the exact voter; if several match, ask which one (show serial numbers);
                  2) tell the user exactly what will change and ask "हे बदल सेव्ह करू का?";
                  3) only after the user clearly agrees (हो / yes / ok), call update_voter with confirmed=true. Then report what was saved.
                - If a tool returns an error, explain it simply.
                """.formatted(leaderName, LocalDate.now(), user.getName(), user.isAdmin() ? "admin" : "karyakarta");
    }

    private ArrayNode tools() {
        ArrayNode t = json.createArrayNode();
        ObjectNode filterProps = json.createObjectNode();
        prop(filterProps, "query", "string", "Words to find in name, relative name, voter id (EPIC), house number or mobile");
        prop(filterProps, "color", "string", "GREEN, YELLOW, RED, or NONE for not yet marked");
        prop(filterProps, "voted", "boolean", "Has voted");
        prop(filterProps, "has_mobile", "boolean", "Has a mobile number saved");
        prop(filterProps, "work_status", "string", "PENDING or DONE");
        prop(filterProps, "surname", "string", "Exact surname in capitals, e.g. JADHAV");
        prop(filterProps, "house_no", "string", "House number");
        prop(filterProps, "section", "string", "Part of the section / galli name, e.g. Kadam Galli");
        prop(filterProps, "gender", "string", "Male or Female");
        prop(filterProps, "min_age", "integer", "Minimum age");
        prop(filterProps, "max_age", "integer", "Maximum age");
        prop(filterProps, "part_no", "integer", "Part (booth) number");
        prop(filterProps, "important", "boolean", "Marked important");
        prop(filterProps, "family_id", "string", "Family id");

        ObjectNode search = fn(t, "search_voters", "Find voters by name or by filters. Returns matches with voter_id.");
        ObjectNode sp = search.putObject("parameters").put("type", "object");
        sp.set("properties", filterProps.deepCopy());
        ((ObjectNode) sp.get("properties")).set("limit", json.createObjectNode().put("type", "integer").put("description", "Max results, default 15"));

        idTool(t, "get_voter", "Full details of one voter, including campaign data.");
        idTool(t, "get_family", "All family members of a voter with their relation to that voter, and the address.");

        ObjectNode stats = fn(t, "get_stats", "Totals: voters, male/female, green/yellow/red, voted, with mobile, pending work, families.");
        ObjectNode stp = stats.putObject("parameters").put("type", "object");
        prop(stp.putObject("properties"), "part_no", "integer", "Optional part number");

        ObjectNode cnt = fn(t, "count_by", "Count voters grouped by a column, largest first. Filters are optional.");
        ObjectNode cp = cnt.putObject("parameters").put("type", "object");
        ObjectNode cprops = filterProps.deepCopy();
        ObjectNode col = cprops.putObject("column").put("type", "string")
                .put("description", "One of: surname, houseNo, section, color, gender, ageGroup, workStatus, partNo, relationType");
        col.putArray("enum").add("surname").add("houseNo").add("section").add("color").add("gender").add("ageGroup").add("workStatus").add("partNo").add("relationType");
        prop(cprops, "limit", "integer", "Max groups, default 20");
        cp.set("properties", cprops);
        cp.putArray("required").add("column");

        fn(t, "get_part_info", "Booth / part details: assembly, village, polling station address and section names.");

        ObjectNode upd = fn(t, "update_voter", "Save campaign data for one voter. Only call after the user confirmed.");
        ObjectNode up = upd.putObject("parameters").put("type", "object");
        ObjectNode uprops = up.putObject("properties");
        prop(uprops, "voter_id", "integer", "voter_id from a search");
        prop(uprops, "color", "string", "GREEN, YELLOW or RED (empty string clears)");
        prop(uprops, "voted", "boolean", "Mark as voted");
        prop(uprops, "important", "boolean", "Mark as important");
        prop(uprops, "mobile", "string", "10 digit mobile number");
        prop(uprops, "notes", "string", "Free notes");
        prop(uprops, "work", "string", "Work or demand of the voter");
        prop(uprops, "work_status", "string", "PENDING or DONE");
        prop(uprops, "confirmed", "boolean", "true only after the user agreed to this exact change");
        up.putArray("required").add("voter_id").add("confirmed");
        return t;
    }

    private ObjectNode fn(ArrayNode t, String name, String desc) {
        return t.addObject().put("name", name).put("description", desc);
    }

    private void idTool(ArrayNode t, String name, String desc) {
        ObjectNode p = fn(t, name, desc).putObject("parameters").put("type", "object");
        prop(p.putObject("properties"), "voter_id", "integer", "voter_id from a search");
        p.putArray("required").add("voter_id");
    }

    private void prop(ObjectNode props, String name, String type, String desc) {
        props.putObject(name).put("type", type).put("description", desc);
    }
}
