# सेतू (Setu): मतदार संपर्क ॲप, डेमो प्रोटोटाइप

माननीय श्री जयंत पाटील यांच्या टीमसाठी मतदार यादी ॲप: PDF मधून मतदार यादी, कुटुंब, ग्रीन/यलो/रेड डॉट, कामं, WhatsApp स्लिप आणि मराठी AI सहाय्यक.

```
backend/   Spring Boot 3.5 (Java 21) API: login, voters, family, PDF OCR import, Gemini chatbot
mobile/    Expo (React Native) app for Android, iPhone and web
render.yaml               Render blueprint (API + web app)
.github/workflows/        APK build on GitHub Actions
```

## कसं चालतं

1. ॲडमिन ॲपमधून मतदार यादीची PDF अपलोड करतो.
2. सर्व्हर Tesseract OCR ने प्रत्येक पानातील 30 चौकटी वाचतो, नात्यांवरून कुटुंबं जोडतो आणि PostgreSQL (Supabase) मध्ये भरतो.
3. कार्यकर्ते शोधतात, कुटुंब पाहतात, डॉट लावतात, मोबाईल/काम/नोंद भरतात. प्रत्येक बदल audit log मध्ये जातो.
4. AI सहाय्यक (Gemini, function calling) तेच काम मराठीत गप्पांमधून करतो. बदल करण्याआधी पुष्टी घेतो.

मतदारांचा डेटा या repo मध्ये ठेवलेला नाही. सुरुवातीला ॲडमिनने PDF अपलोड करावी.

## लॉगिन

- ॲडमिन: मोबाईल `ADMIN_MOBILE`, activation code `ADMIN_CODE` (Render वर ठेवलेले).
- डेमो कार्यकर्ता: `8888888888`, code `SETUDEMO`.
- पहिल्यांदा: मोबाईल + activation code + नवीन PIN. अकाउंट त्या फोनशी जोडलं जातं. नंतर मोबाईल + PIN.
- ॲडमिन नवीन युजर बनवतो, code WhatsApp वर पाठवतो, ब्लॉक किंवा reset करू शकतो.

## Render वरचे environment variables

| नाव | काय |
|---|---|
| `DB_URL` | `jdbc:postgresql://<pooler-host>:5432/postgres` (Supabase → Connect → Session pooler) |
| `DB_USER` | `postgres.<project-ref>` |
| `DB_PASSWORD` | Supabase डेटाबेस पासवर्ड |
| `GEMINI_API_KEY` | Google AI Studio key |
| `SUPABASE_URL` | `https://<project-ref>.supabase.co` |
| `SUPABASE_SECRET_KEY` | Supabase secret key (`sb_secret_...`) |
| `ADMIN_MOBILE`, `ADMIN_CODE` | पहिला ॲडमिन |
| `GEMINI_MODEL` (ऐच्छिक) | default `gemini-4-hydrogen`, नसेल तर `gemini-flash-latest` |

## लोकल चालवणं

```bash
cd backend && mvn spring-boot:run          # needs PostgreSQL + tesseract
cd mobile && npm install && npx expo start # scan the QR with Expo Go
```

## APK

`main` मध्ये `mobile/` बदलला की GitHub Actions APK बनवतं आणि **Releases** पानावर टाकतं. ॲप कोणत्या सर्व्हरशी बोलेल ते repository variable `API_URL` ने ठरतं. हे ॲपमध्ये "अधिक → सर्व्हरचा पत्ता" मधूनही बदलता येतं.

## डेमोसाठी मर्यादा

- Gemini free tier ला पाठवलेला मजकूर Google स्वतःच्या सुधारणांसाठी वापरू शकतं, म्हणून डेमोमध्ये खरी वैयक्तिक माहिती (मोबाईल, राजकीय कल) टाकू नका.
- Render free सर्व्हर 15 मिनिटं वापर नसेल तर झोपतो. पहिला request सुमारे 1 मिनिट घेतो.
- OCR इंग्रजी मतदार यादीसाठी आहे. काही नोंदी "तपासायच्या" म्हणून दिसतात, त्या ॲडमिनने दुरुस्त कराव्यात.
