package com.faturatakip.backend.insight;

import com.faturatakip.backend.summary.SummaryResponse;
import com.faturatakip.backend.summary.SummaryResponse.CategorySummary;
import com.faturatakip.backend.summary.SummaryService;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Service
public class InsightService {

    private static final Logger log = LoggerFactory.getLogger(InsightService.class);
    private static final String TOOL_NAME = "fatura_analizi";

    private static final String SYSTEM_PROMPT = """
            Sen, kişisel ev faturalarını analiz eden yardımcı bir finans asistanısın.
            Kullanıcıya Türkçe, sade, samimi ama profesyonel bir dille yazarsın.
            Sana bir aya ait fatura özeti verilecek: toplamlar, kategori bazında geçen aya göre
            değişimler, tüketim miktarları ve birim fiyatlar.

            Kurallar:
            - Yalnızca verilen rakamlara dayan. Verilmeyen bilgiyi (hava durumu, tarife, kampanya vb.)
              kesinmiş gibi söyleme; olası nedenleri "olabilir" diyerek belirt.
            - Tutar artışının nedenini ayırt et: tüketim artmadan tutar artıyorsa birim fiyat (zam)
              etkilidir; tüketim de artıyorsa kullanım alışkanlığı etkilidir.
            - Öneriler somut ve uygulanabilir olsun, her biri belirli bir kategoriyle ilgili olsun.
            - Tutarları Türk lirası olarak yaz, verilmeyen yüzde veya rakam uydurma.
            - Veri yetersizse (örneğin geçen ay verisi yoksa) bunu açıkça söyle.
            - Cevabını mutlaka fatura_analizi aracını çağırarak ver, düz metin yazma.
            """;

    private final SummaryService summaryService;
    private final RestClient client;
    private final String apiKey;
    private final String model;

    public InsightService(SummaryService summaryService,
                          @Value("${anthropic.api-key:}") String apiKey,
                          @Value("${anthropic.model}") String model) {
        this.summaryService = summaryService;
        this.client = RestClient.builder().baseUrl("https://api.anthropic.com").build();
        this.apiKey = apiKey;
        this.model = model;
    }

    // Claude'un cevabının sadece ihtiyacımız olan kısmı
    @JsonIgnoreProperties(ignoreUnknown = true)
    record ClaudeResponse(List<ContentBlock> content) {
        @JsonIgnoreProperties(ignoreUnknown = true)
        record ContentBlock(String type, Map<String, Object> input) {
        }
    }

    public Map<String, Object> generate(LocalDate period) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Claude API anahtarı ayarlanmamış.");
        }

        SummaryResponse summary = summaryService.monthly(period);
        if (summary.categories().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Bu ay ve geçen ay için fatura yok.");
        }

        Map<String, Object> body = Map.of(
                "model", model,
                "max_tokens", 2000,
                "system", SYSTEM_PROMPT,
                "tools", List.of(analysisTool()),
                "tool_choice", Map.of("type", "auto"),
                "messages", List.of(Map.of("role", "user", "content", describe(summary))));

        ClaudeResponse response;
        try {
            response = client.post()
                    .uri("/v1/messages")
                    .header("x-api-key", apiKey)
                    .header("anthropic-version", "2023-06-01")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(ClaudeResponse.class);
        } catch (RestClientResponseException e) {
            log.error("Claude API hatası: {} {}", e.getStatusCode(), e.getResponseBodyAsString());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Claude API hata verdi (kod " + e.getStatusCode().value() + "). Anahtarı ve krediyi kontrol et.");
        } catch (RestClientException e) {
            log.error("Claude API'ye ulaşılamadı", e);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Claude API'ye ulaşılamadı.");
        }

        if (response != null && response.content() != null) {
            for (ClaudeResponse.ContentBlock block : response.content()) {
                if ("tool_use".equals(block.type()) && block.input() != null) {
                    return block.input();
                }
            }
        }
        throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Claude'dan beklenen yanıt alınamadı.");
    }

    // Claude'un dolduracağı "form"un tanımı
    private static Map<String, Object> analysisTool() {
        Map<String, Object> recommendation = Map.of(
                "type", "object",
                "properties", Map.of(
                        "kategori", Map.of("type", "string", "description", "İlgili fatura kategorisi"),
                        "baslik", Map.of("type", "string", "description", "Kısa öneri başlığı"),
                        "aciklama", Map.of("type", "string",
                                "description", "Somut, uygulanabilir öneri ve neden işe yarayacağı")),
                "required", List.of("kategori", "baslik", "aciklama"));

        Map<String, Object> schema = Map.of(
                "type", "object",
                "properties", Map.of(
                        "ozet", Map.of("type", "string", "description", "2-3 cümlelik genel değerlendirme"),
                        "onemli_degisiklikler", Map.of(
                                "type", "array",
                                "items", Map.of("type", "string"),
                                "description", "Geçen aya göre öne çıkan değişiklikler ve olası nedenleri (2-4 madde)"),
                        "oneriler", Map.of(
                                "type", "array",
                                "items", recommendation,
                                "description", "Tasarruf önerileri (2-4 madde)")),
                "required", List.of("ozet", "onemli_degisiklikler", "oneriler"));

        return Map.of(
                "name", TOOL_NAME,
                "description", "Aylık fatura özetini analiz eder ve sonucu yapılandırılmış biçimde döndürür.",
                "input_schema", schema);
    }

    // Özeti Claude'a gönderilecek düz metne çevirir
    private String describe(SummaryResponse s) {
        StringBuilder sb = new StringBuilder();
        sb.append("Dönem: ").append(s.period())
                .append(" (karşılaştırılan ay: ").append(s.previousPeriod()).append(")\n");
        sb.append("Toplam harcama: ").append(tl(s.total()))
                .append("; geçen ay: ").append(tl(s.previousTotal()))
                .append("; fark: ").append(tl(s.difference())).append(percent(s.differencePercent()))
                .append("\n\nKategoriler:\n");

        for (CategorySummary c : s.categories()) {
            sb.append("- ").append(c.category())
                    .append(": bu ay ").append(tl(c.amount()))
                    .append(", geçen ay ").append(tl(c.previousAmount()))
                    .append(", fark ").append(tl(c.difference())).append(percent(c.differencePercent()));
            String unit = c.unit() == null ? "" : c.unit();
            if (c.consumption() != null) {
                sb.append("; tüketim ").append(plain(c.consumption())).append(" ").append(unit);
                if (c.previousConsumption() != null) {
                    sb.append(" (geçen ay ").append(plain(c.previousConsumption())).append(")");
                }
            }
            if (c.unitPrice() != null) {
                sb.append("; birim fiyat ").append(tl(c.unitPrice())).append("/").append(unit);
                if (c.previousUnitPrice() != null) {
                    sb.append(" (geçen ay ").append(tl(c.previousUnitPrice())).append(")");
                }
            }
            sb.append("\n");
        }
        return sb.toString();
    }

    private static String tl(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP).toPlainString() + " TL";
    }

    private static String plain(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString();
    }

    private static String percent(BigDecimal value) {
        return value == null ? "" : " (%" + value.toPlainString() + ")";
    }
}