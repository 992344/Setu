package com.setu.service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.io.IOUtils;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.List;
import java.util.concurrent.*;
import java.util.function.IntConsumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads an image-only electoral roll PDF (3 x 10 voter boxes per page) with Tesseract.
 * Box borders are found from long dark horizontal lines, so no fixed coordinates are needed.
 */
@Service
public class OcrService {
    private static final Logger log = LoggerFactory.getLogger(OcrService.class);

    private final String tesseract;
    private final int threads;

    public OcrService(@Value("${setu.ocr.tesseract:tesseract}") String tesseract,
                      @Value("${setu.ocr.threads:2}") int threads) {
        this.tesseract = tesseract;
        this.threads = Math.max(1, threads);
    }

    public record Row(Integer serial, String epic, String name, String relation, String relativeName,
                      String houseNo, Integer age, String gender, String section, int page, boolean needsReview) {}

    public record Result(Integer partNo, String assembly, String village, String pollingStation,
                         List<String> sections, int pages, List<Row> rows) {}

    public Result read(File pdf, IntConsumer onPage) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        // Keep the PDF's streams in a temp file, not on the heap: the free server has only 512 MB in total.
        try (PDDocument doc = Loader.loadPDF(pdf, IOUtils.createTempFileOnlyStreamCache())) {
            PDFRenderer renderer = new PDFRenderer(doc);
            int pages = doc.getNumberOfPages();
            List<Row> rows = new ArrayList<>();
            Integer partNo = null;
            String assembly = null, village = null, station = null;
            LinkedHashSet<String> sections = new LinkedHashSet<>();

            for (int i = 0; i < pages; i++) {
                float widthPt = doc.getPage(i).getMediaBox().getWidth();
                float dpi = Math.min(300f, Math.max(72f, 2000f / (widthPt / 72f)));
                BufferedImage img = renderer.renderImageWithDPI(i, dpi, ImageType.GRAY);
                List<Rectangle> boxes = findBoxes(img);
                if (i == 0 || boxes.isEmpty()) {
                    if (i == 0) {
                        String t = ocr(img, 4);
                        partNo = firstInt(t, "Part\\s*No\\.?\\s*[:;]?\\s*(\\d+)", partNo);
                        village = first(t, "Main Town or Village\\s*[:;]?\\s*([A-Za-z .-]+)", village);
                        assembly = first(t, "Assembly Constituency\\s*:?\\s*(\\d+\\s*-\\s*[A-Za-z]+)", assembly);
                        Matcher m = Pattern.compile("Address of Polling Station[^\\n]*\\n+(?:[^\\n]*\\n+)?([^\\n]*Building[^\\n]*|[^\\n]*,[^\\n]*)").matcher(t);
                        if (m.find()) station = m.group(1).trim();
                    }
                    onPage.accept(i + 1);
                    continue;
                }
                String header = ocr(img.getSubimage(0, 0, img.getWidth(), Math.max(20, (int) (img.getHeight() * 0.035))), 6);
                String section = first(header, "Section No and Name\\s*[:;]?\\s*(.+)", null);
                if (section != null) sections.add(section);
                partNo = firstInt(header, "Part\\s*No\\.?\\s*[:;]?\\s*(\\d+)", partNo);
                assembly = first(header, "Name\\s*[:;]\\s*(\\d+\\s*-\\s*[A-Za-z]+)", assembly);

                final int pageNo = i + 1;
                List<Future<Row>> futures = new ArrayList<>();
                for (Rectangle b : boxes) futures.add(pool.submit(() -> readBox(img, b, section, pageNo)));
                for (Future<Row> f : futures) {
                    Row r = f.get();
                    if (r.name() != null || r.epic() != null) rows.add(r);
                }
                img.flush();
                onPage.accept(i + 1);
            }
            fixSerials(rows);
            return new Result(partNo, assembly, village, station, new ArrayList<>(sections), pages, rows);
        } finally {
            pool.shutdownNow();
        }
    }

    /** Voter boxes: bands between long horizontal lines, split into columns by the runs on the top border. */
    static List<Rectangle> findBoxes(BufferedImage img) {
        int w = img.getWidth(), h = img.getHeight();
        var raster = img.getRaster();
        // a "line" row holds at least one long dark run (a box border), even if the row has a single box
        boolean[] isLine = new boolean[h];
        int[] px = new int[w];
        for (int y = 0; y < h; y++) {
            raster.getPixels(0, y, w, 1, px);
            int run = 0, gap = 0, best = 0;
            for (int x = 0; x < w; x++) {
                if (px[x] < 140) { run += gap + 1; gap = 0; }
                else if (run > 0 && ++gap > 4) { best = Math.max(best, run); run = 0; gap = 0; }
            }
            best = Math.max(best, run);
            isLine[y] = best > w * 0.2;
        }
        List<Integer> lines = new ArrayList<>();
        for (int y = 0; y < h; y++) {
            if (isLine[y]) {
                int start = y;
                while (y + 1 < h && isLine[y + 1]) y++;
                lines.add((start + y) / 2);
            }
        }
        List<Rectangle> boxes = new ArrayList<>();
        for (int i = 0; i + 1 < lines.size(); i++) {
            int top = lines.get(i), bottom = lines.get(i + 1);
            int bh = bottom - top;
            if (bh < h * 0.05 || bh > h * 0.2) continue;
            raster.getPixels(0, top, w, 1, px);
            int x = 0;
            while (x < w) {
                if (px[x] >= 140) { x++; continue; }
                int s = x, gap = 0;
                while (x < w && gap <= 4) {
                    if (px[x] < 140) gap = 0; else gap++;
                    x++;
                }
                int len = x - gap - s;
                if (len > w * 0.2 && len < w * 0.4) boxes.add(new Rectangle(s, top, len, bh));
            }
        }
        boxes.sort(Comparator.comparingInt((Rectangle r) -> r.y).thenComparingInt(r -> r.x));
        return boxes;
    }

    private Row readBox(BufferedImage page, Rectangle b, String section, int pageNo) throws Exception {
        int hh = (int) (b.height * 0.17);
        BufferedImage headImg = page.getSubimage(b.x, b.y, b.width, Math.max(10, hh));
        BufferedImage bodyImg = page.getSubimage(b.x, b.y + hh, (int) (b.width * 0.73), (int) (b.height * 0.58));
        String head = ocr(headImg, 6);
        String body = ocr(scale(bodyImg, 1.5), 6).replace('|', 'I');
        // join name lines that wrapped onto a second line
        body = body.replaceAll("\\n(?!\\s*(?:[A-Z][a-z]+'?s?\\s*(?:Name|Number)|Age|Name|House))", " ");

        Integer serial = firstInt(head, "\\b(\\d{1,4})\\b", null);
        String epic = first(head.replace(" ", ""), "([A-Z]{2,3}\\d{6,7})", null);
        String name = first(body, "Name\\s*[:;]\\s*([^\\n]+?)(?=\\s*(?:Father|Husband|Mother|Wife|Other)|\\n|$)", null);
        String relation = null, relative = null;
        Matcher m = Pattern.compile("(Father|Husband|Mother|Wife|Other)\\S*\\s*Name\\s*[:;]?\\s*([^\\n]+)").matcher(body);
        if (m.find()) {
            relation = m.group(1);
            relative = m.group(2).replaceAll("\\s*House\\s*Number.*$", "").trim();
        }
        String house = first(body, "House\\s*Number[ \\t]*[:;]?[ \\t]*([^\\n]*)", "");
        if (house != null && house.trim().startsWith("Age")) house = "";
        house = FamilyLinker.cleanHouse(house);
        Integer age = firstInt(body, "Age\\s*[:;]?\\s*(\\d{1,3})", null);
        String gender = first(body, "Gender\\s*[:;]?\\s*(Male|Female|Third\\w*)", null);
        if (name != null) name = name.replaceAll("\\s+", " ").trim();
        boolean review = epic == null || name == null || relative == null || age == null || gender == null;
        return new Row(serial, epic, name, relation, relative, house, age, gender, section, pageNo, review);
    }

    static void fixSerials(List<Row> rows) {
        Integer prev = null;
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            Integer s = r.serial();
            if (prev != null && (s == null || s != prev + 1)) {
                Integer next = i + 1 < rows.size() ? rows.get(i + 1).serial() : null;
                if (s == null || next == null || next != s + 1) s = prev + 1;
            } else if (prev == null && s == null) s = 1;
            if (!Objects.equals(s, r.serial()))
                rows.set(i, new Row(s, r.epic(), r.name(), r.relation(), r.relativeName(), r.houseNo(), r.age(),
                        r.gender(), r.section(), r.page(), r.needsReview()));
            prev = s;
        }
    }

    private static BufferedImage scale(BufferedImage src, double f) {
        int w = (int) (src.getWidth() * f), h = (int) (src.getHeight() * f);
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(src, 0, 0, w, h, null);
        g.dispose();
        return out;
    }

    String ocr(BufferedImage img, int psm) throws Exception {
        ByteArrayOutputStream png = new ByteArrayOutputStream();
        ImageIO.write(img, "png", png);
        Process p = new ProcessBuilder(tesseract, "stdin", "stdout", "--psm", String.valueOf(psm), "-l", "eng")
                .redirectError(ProcessBuilder.Redirect.DISCARD).start();
        try (OutputStream os = p.getOutputStream()) {
            os.write(png.toByteArray());
        }
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        if (!p.waitFor(60, TimeUnit.SECONDS)) {
            p.destroyForcibly();
            log.warn("tesseract timed out");
        }
        return out;
    }

    private static String first(String text, String regex, String dflt) {
        Matcher m = Pattern.compile(regex).matcher(text);
        return m.find() ? m.group(1).trim() : dflt;
    }

    private static Integer firstInt(String text, String regex, Integer dflt) {
        String s = first(text, regex, null);
        try {
            return s == null ? dflt : Integer.valueOf(s);
        } catch (NumberFormatException e) {
            return dflt;
        }
    }
}
