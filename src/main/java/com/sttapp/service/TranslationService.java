package com.sttapp.service;

import com.sttapp.dto.TranslationResponse;
import com.sttapp.model.Transcription;
import com.sttapp.model.Translation;
import com.sttapp.model.User;
import com.sttapp.repository.TranscriptionRepository;
import com.sttapp.repository.TranslationRepository;
import com.sttapp.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;

@Service
public class TranslationService {

    @Autowired
    private TranslationRepository translationRepository;

    @Autowired
    private TranscriptionRepository transcriptionRepository;

    @Autowired
    private UserRepository userRepository;

    @Transactional
    public TranslationResponse translateTranscription(Long transcriptionId, String languageCode, String email) {
        // 1. Fetch current user
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Authenticated user not found."));

        // 2. Fetch transcription
        Transcription transcription = transcriptionRepository.findById(transcriptionId)
                .orElseThrow(() -> new RuntimeException("Transcription not found with ID: " + transcriptionId));

        // 3. Security check: ownership verification
        if (!transcription.getUser().getId().equals(user.getId())) {
            throw new RuntimeException("Unauthorized: You do not own this transcription.");
        }

        String targetLanguage = getLanguageName(languageCode);
        String originalText = transcription.getTranscript();

        // 4. Check if we already have this translation
        Optional<Translation> existingOpt = translationRepository.findByTranscriptionAndLanguageCode(transcription, languageCode);
        
        // 5. Perform translation (API call with Mock fallback)
        String translatedText = translateLongText(originalText, languageCode);
        if (translatedText == null) {
            translatedText = generateMockTranslation(originalText, targetLanguage, languageCode);
        }

        Translation translation;
        if (existingOpt.isPresent()) {
            translation = existingOpt.get();
            translation.setTranslatedText(translatedText);
            translation.setCreatedAt(LocalDateTime.now());
        } else {
            translation = new Translation(transcription, targetLanguage, languageCode, translatedText);
        }

        Translation saved = translationRepository.save(translation);
        return mapToResponse(saved);
    }

    private String getLanguageName(String code) {
        switch (code.toLowerCase()) {
            case "es": return "Spanish";
            case "fr": return "French";
            case "de": return "German";
            case "it": return "Italian";
            case "zh": return "Chinese";
            case "hi": return "Hindi";
            case "bn": return "Bengali";
            default: return code.toUpperCase();
        }
    }

    private String translateLongText(String text, String targetCode) {
        if (text == null || text.trim().isEmpty()) {
            return "";
        }

        // Split text by newlines or sentence punctuation followed by a space
        String[] parts = text.split("(?<=\\n)|(?<=\\.\\s)|(?<=\\?\\s)|(?<=\\!\\s)");
        StringBuilder translatedBuilder = new StringBuilder();
        StringBuilder currentChunk = new StringBuilder();

        for (String part : parts) {
            // Handle edge case where a single sentence exceeds the 450 character safe boundary
            if (part.length() > 450) {
                // If there's content in the current chunk, translate it first
                if (currentChunk.length() > 0) {
                    String translated = callTranslationApi(currentChunk.toString(), targetCode);
                    if (translated == null) return null;
                    translatedBuilder.append(translated);
                    currentChunk.setLength(0);
                }
                
                // Translate the long sentence in slices
                int start = 0;
                while (start < part.length()) {
                    int end = Math.min(start + 400, part.length());
                    String subPart = part.substring(start, end);
                    String translatedSub = callTranslationApi(subPart, targetCode);
                    if (translatedSub == null) return null;
                    translatedBuilder.append(translatedSub);
                    start = end;
                }
                continue;
            }

            // If adding this part exceeds 450 characters, translate the current chunk
            if (currentChunk.length() + part.length() > 450) {
                if (currentChunk.length() > 0) {
                    String translated = callTranslationApi(currentChunk.toString(), targetCode);
                    if (translated == null) return null;
                    translatedBuilder.append(translated);
                    currentChunk.setLength(0);
                }
            }
            currentChunk.append(part);
        }

        // Translate any remaining text
        if (currentChunk.length() > 0) {
            String translated = callTranslationApi(currentChunk.toString(), targetCode);
            if (translated == null) return null;
            translatedBuilder.append(translated);
        }

        return translatedBuilder.toString();
    }

    private String detectSourceLanguage(String text) {
        if (text == null) return "en";
        // Check for Devanagari characters (Devanagari Unicode block: \u0900 to \u097F)
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= '\u0900' && c <= '\u097F') {
                return "hi";
            }
        }
        return "en";
    }

    private String callTranslationApi(String text, String targetCode) {
        System.out.println("callTranslationApi input: " + text.substring(0, Math.min(20, text.length())) + "... Length: " + text.length() + ", Target: " + targetCode);
        try {
            String url = "https://api.mymemory.translated.net/get";
            String sourceCode = detectSourceLanguage(text);
            System.out.println("Detected source language: " + sourceCode);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

            org.springframework.util.MultiValueMap<String, String> map = new org.springframework.util.LinkedMultiValueMap<>();
            map.add("q", text);
            map.add("langpair", sourceCode + "|" + targetCode);

            HttpEntity<org.springframework.util.MultiValueMap<String, String>> requestEntity = new HttpEntity<>(map, headers);

            RestTemplate restTemplate = new RestTemplate();
            ResponseEntity<Map> response = restTemplate.postForEntity(url, requestEntity, Map.class);
            System.out.println("Response status: " + response.getStatusCode());
            if (response.getBody() != null) {
                System.out.println("Response body: " + response.getBody().toString());
                Map responseData = (Map) response.getBody().get("responseData");
                if (responseData != null) {
                    String translatedText = (String) responseData.get("translatedText");
                    if (translatedText != null && !translatedText.trim().isEmpty()) {
                        System.out.println("Translated text snippet: " + translatedText.substring(0, Math.min(20, translatedText.length())));
                        String upper = translatedText.toUpperCase();
                        if (!upper.contains("LIMIT EXCEDED") && !upper.contains("LIMIT EXCEEDED") && !upper.contains("INVALID SOURCE LANGUAGE")) {
                            return translatedText;
                        } else {
                            System.out.println("API response contained a warning keyword. Upper: " + upper);
                        }
                    } else {
                        System.out.println("translatedText was null or empty");
                    }
                } else {
                    System.out.println("responseData was null");
                }
            } else {
                System.out.println("Response body was null");
            }
        } catch (Exception e) {
            System.err.println("External MyMemory Translation API failed: " + e.getClass().getName() + " - " + e.getMessage());
            e.printStackTrace();
        }
        return null;
    }

    private String generateMockTranslation(String text, String targetLanguage, String code) {
        // If it contains the mock transcription signature, return pre-made high-quality translations
        if (text.contains("simulated transcript") || text.contains("Hello and welcome")) {
            switch (code.toLowerCase()) {
                case "es":
                    return "¡Hola y bienvenido! Gracias por probar esta aplicación de voz a texto. Esta nota de voz se ha cargado con éxito en el backend de Spring Boot, se ha guardado en el disco local dentro del directorio de almacenamiento y se ha registrado en nuestra base de datos. Todo funciona perfectamente. Para conectar un proveedor de reconocimiento de voz en vivo, simplemente actualice su 'assemblyai.api.key' y configure 'speech.mock-mode=false' en application.properties. ¡Que tenga un excelente día!";
                case "fr":
                    return "Bonjour et bienvenue ! Merci d'avoir testé cette application de transcription vocale. Cette note vocale a été téléchargée avec succès sur le backend Spring Boot, enregistrée sur le disque local dans le répertoire de stockage et enregistrée dans notre base de données. Tout fonctionne parfaitement. Pour connecter un fournisseur de reconnaissance vocale en direct, mettez simplement à jour votre 'assemblyai.api.key' et activez 'speech.mock-mode=false' dans application.properties. Bonne journée !";
                case "de":
                    return "Hallo und willkommen! Vielen Dank, dass Sie diese Sprache-zu-Text-Anwendung testen. Diese Sprachnotiz wurde erfolgreich auf das Spring Boot-Backend hochgeladen, auf der lokalen Festplatte im Speicherverzeichnis gespeichert und in unserer Datenbank registriert. Alles funktioniert perfekt. Um einen Live-Spracherkennungsanbieter anzubinden, aktualisieren Sie einfach Ihren 'assemblyai.api.key' und setzen Sie 'speech.mock-mode=false' in application.properties. Haben Sie einen schönen Tag!";
                case "it":
                    return "Ciao e benvenuto! Grazie per aver provato questa applicazione di riconoscimento vocale. Questa nota vocale è stata caricata con successo nel backend Spring Boot, salvata sul disco locale all'interno della directory di archiviazione e registrata nel nostro database. Tutto funziona perfettamente. Per connettere un provider di riconoscimento vocale dal vivo, aggiorna semplicemente la tua 'assemblyai.api.key' e imposta 'speech.mock-mode=false' in application.properties. Buona giornata!";
                case "zh":
                    return "您好，欢迎！感谢您测试此语音转文本应用程序。此语音留言已成功上传到 Spring Boot 后端，保存在存储目录内的本地磁盘上，并在我们的数据库中注册。一切运行完美。要连接实时语音识别提供商，只需更新 application.properties 中的 'assemblyai.api.key' 并设置 'speech.mock-mode=false'。祝您度过美好的一天！";
                case "hi":
                    return "नमस्ते और आपका स्वागत है! इस स्पीच-टू-टेक्स्ट एप्लिकेशन का परीक्षण करने के लिए धन्यवाद। यह वॉयस नोट स्प्रिंग बूट बैकएंड पर सफलतापूर्वक अपलोड किया गया है, स्टोरेज डायरेक्टरी के अंदर स्थानीय डिस्क पर सहेजा गया है, और हमारे डेटाबेस में पंजीकृत किया गया है। सब कुछ पूरी तरह से काम कर रहा है। लाइव स्पीच रिकग्निशन प्रदाता को जोड़ने के लिए, बस अपनी 'assemblyai.api.key' अपडेट करें और application.properties में 'speech.mock-mode=false' सेट करें। आपका दिन शुभ हो!";
                case "bn":
                    return "হ্যালো এবং স্বাগত! এই স্পীচ-টু-টেক্সট অ্যাপ্লিকেশনটি পরীক্ষা করার জন্য আপনাকে ধন্যবাদ। এই ভয়েস নোটটি সফলভাবে স্প্রিং বুট ব্যাকএন্ডে আপলোড করা হয়েছে, স্টোরেজ ডিরেক্টরির ভিতরের লোকাল ডিস্কে সংরক্ষণ করা হয়েছে এবং আমাদের ডাটাবেসে নিবন্ধিত হয়েছে। সবকিছু নিখুঁতভাবে কাজ করছে। একটি লাইভ স্পীচ রিকগনিশন প্রদানকারীকে সংযুক্ত করতে, কেবল আপনার application.properties-এ 'assemblyai.api.key' আপডেট করুন এবং 'speech.mock-mode=false' সেট করুন। আপনার দিনটি শুভ হোক!";
            }
        }

        // Generic mock translation fallback
        return "[Simulated Translation to " + targetLanguage + "]\n\n" +
                text.replace("Hello", "Hola/Bonjour/Hallo")
                    .replace("welcome", "bienvenido/bienvenue/willkommen")
                    .replace("thank you", "gracias/merci/danke")
                    .replace("Everything is working perfectly", "Todo funciona perfectamente / Tout fonctionne parfaitement");
    }

    public TranslationResponse mapToResponse(Translation translation) {
        return new TranslationResponse(
                translation.getId(),
                translation.getTargetLanguage(),
                translation.getLanguageCode(),
                translation.getTranslatedText(),
                translation.getCreatedAt()
        );
    }
}
