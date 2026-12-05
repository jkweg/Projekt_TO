package pl.agh.to.biuropodrozy.csv;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import pl.agh.to.biuropodrozy.web.FlashMessages;

/**
 * Eksport i import danych w przeglądarce.
 *
 * <p>Import przebiega w dwóch krokach: przesłany plik jest sprawdzany i pokazywane jest podsumowanie
 * (baza bez zmian), a dane są zastępowane dopiero po potwierdzeniu. Potwierdzenie przesyła treść pliku
 * ponownie i jest ona sprawdzana od nowa, więc serwer nie przechowuje pliku między krokami.
 */
@Controller
@RequestMapping("/csv")
public class CsvController {

    static final MediaType TEXT_CSV_UTF8 = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private static final String VIEW = "csv/index";

    private final CsvExportService exporter;
    private final CsvImportService importer;

    public CsvController(CsvExportService exporter, CsvImportService importer) {
        this.exporter = exporter;
        this.importer = importer;
    }

    @GetMapping
    public String index() {
        return VIEW;
    }

    /** Plik CSV w UTF-8 z BOM, dzięki czemu arkusz kalkulacyjny poprawnie pokazuje polskie znaki. */
    @GetMapping("/export")
    public ResponseEntity<byte[]> export() {
        byte[] content = exporter.exportAll().getBytes(StandardCharsets.UTF_8);
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename("biuro-podrozy-" + LocalDate.now() + ".csv", StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .contentType(TEXT_CSV_UTF8)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(content);
    }

    @PostMapping("/import")
    public String preview(@RequestParam("file") MultipartFile file, Model model) {
        if (file.isEmpty()) {
            return showErrors(model, List.of("Wybierz plik CSV do importu."));
        }
        String content;
        try {
            content = decodeUtf8(file.getBytes());
        } catch (CharacterCodingException e) {
            return showErrors(model, List.of("Plik nie jest zapisany w kodowaniu UTF-8. "
                    + "Zapisz go jako „CSV UTF-8” i spróbuj ponownie."));
        } catch (IOException e) {
            return showErrors(model, List.of("Nie udało się odczytać przesłanego pliku."));
        }
        try {
            model.addAttribute("summary", importer.preview(content));
            model.addAttribute("fileName", file.getOriginalFilename());
            model.addAttribute("content", content);
            return "csv/preview";
        } catch (CsvImportException e) {
            return showErrors(model, e.getErrors());
        }
    }

    @PostMapping("/import/confirm")
    public String confirm(@RequestParam("content") String content, Model model, RedirectAttributes redirect) {
        try {
            ImportSummary summary = importer.replaceAllData(content);
            FlashMessages.success(redirect, "Zaimportowano dane z pliku CSV (" + summary.describe() + ").");
            return "redirect:/contracts";
        } catch (CsvImportException e) {
            return showErrors(model, e.getErrors());
        }
    }

    private String showErrors(Model model, List<String> errors) {
        model.addAttribute("importErrors", errors);
        return VIEW;
    }

    /** Dekoduje bajty jako UTF-8 i odrzuca plik zapisany w innym kodowaniu (np. Windows-1250). */
    private static String decodeUtf8(byte[] bytes) throws CharacterCodingException {
        return StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString();
    }
}
