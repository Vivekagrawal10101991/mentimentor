package com.mentormarketplace.questionbank;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.mentormarketplace.admin.ops.support.AdminActorResolver.AdminActor;
import com.mentormarketplace.admin.service.AdminAuditService;
import com.mentormarketplace.common.exception.BadRequestException;
import com.mentormarketplace.questionbank.QuestionBankDtos.RowProblem;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

class QuestionSheetImporterTest {

    private static final String HEADER = row(1, "Subject*", "Class or exam", "Chapter*", "Topic", "Subtopic",
            "Difficulty*", "Question*", "Option A", "Option B", "Option C", "Correct option", "Written answer");

    private final BankQuestionRepository questions = mock(BankQuestionRepository.class);
    private final QuestionSheetImporter importer =
            new QuestionSheetImporter(questions, mock(AdminAuditService.class));
    private final List<BankQuestion> saved = new ArrayList<>();

    @BeforeEach
    void setUp() {
        when(questions.saveAll(any())).thenAnswer(call -> {
            call.<Iterable<BankQuestion>>getArgument(0).forEach(saved::add);
            return saved;
        });
    }

    @Test
    void addsMultipleChoiceAndWrittenQuestions() throws Exception {
        var result = upload(true,
                row(2, "Maths", "Class 7", "Integers", "Primes", "", "medium", "Which are prime?", "2", "9", "11", "a, C", ""),
                row(3, "maths", "class 7", "INTEGERS", "", "", "Easy", "What is 2 + 2?", "", "", "", "", "4"));

        assertEquals(2, result.added());
        assertTrue(result.problems().isEmpty());
        BankQuestion first = saved.getFirst();
        assertEquals(List.of("2", "9", "11"), first.getOptions());
        assertEquals(List.of(0, 2), first.getCorrectOptions());
        assertEquals(Difficulty.MEDIUM, first.getDifficulty());
        assertEquals(ReviewStatus.APPROVED, first.getStatus());
        assertNull(first.missingForApproval());
        BankQuestion second = saved.getLast();
        assertEquals(QuestionType.SHORT_ANSWER, second.getType());
        assertEquals("Maths/Class 7/Integers", second.getSubject() + "/" + second.getGrade() + "/" + second.getChapter());
        assertNull(second.missingForApproval());
    }

    @Test
    void savesGoodRowsAndExplainsTheOthers() throws Exception {
        String[] good = {"Maths", "", "Integers", "", "", "Easy", "Pick", "x", "y", "", "B", ""};
        var result = upload(false,
                row(2, good),
                row(3, good),
                row(4, with(good, 6, "")),
                row(5, with(good, 5, "Tough")),
                row(6, with(good, 10, "y")),
                row(7, with(good, 10, "C")),
                row(8, with(with(good, 8, ""), 9, "z")),
                row(9, with(with(good, 7, ""), 8, "")),
                row(10, with(good, 10, "")),
                row(11, "", "", "", "", "", "", "", "", "", "", "", ""));

        assertEquals(1, result.added());
        assertEquals(1, result.alreadyInBank());
        assertEquals(List.of(4, 5, 6, 7, 8, 9, 10), result.problems().stream().map(RowProblem::row).toList());
        assertEquals("Question is empty", result.problems().getFirst().problem());
        assertEquals(ReviewStatus.DRAFT, saved.getFirst().getStatus());
    }

    @Test
    void leavesOutQuestionsAlreadyInTheBank() throws Exception {
        when(questions.findKnownFingerprints(any())).thenAnswer(call -> List.copyOf(call.getArgument(0)));
        var result = upload(false, row(2, "Maths", "", "Integers", "", "", "Easy", "Pick", "x", "y", "", "B", ""));
        assertEquals(0, result.added());
        assertEquals(1, result.alreadyInBank());
    }

    @Test
    void readsNumbersAsTypedAndRefusesDates() throws Exception {
        var result = upload(false,
                "<row r='2'>" + text("A2", "Maths") + text("C2", "Fractions") + text("F2", "Easy") + text("G2", "0.1 + 0.2?")
                        + "<c r='H2'><v>0.30000000000000004</v></c><c r='I2'><v>5</v></c>"
                        + "<c r='J2' s='2'><v>0.255</v></c>" + text("K2", "A") + "</row>",
                "<row r='3'>" + text("A3", "Maths") + text("C3", "Fractions") + text("F3", "Easy") + text("G3", "Half?")
                        + "<c r='H3' s='1'><v>46054</v></c>" + text("I3", "3") + text("K3", "A") + "</row>");
        assertEquals(List.of("0.3", "5", "25.5%"), saved.getFirst().getOptions());
        assertEquals(1, result.problems().size());
        assertTrue(result.problems().getFirst().problem().contains("into a date"));
    }

    @Test
    void refusesOtherFilesAndOtherLayouts() {
        assertThrows(BadRequestException.class, () -> send("hello".getBytes(StandardCharsets.UTF_8), false));
        assertThrows(BadRequestException.class, () -> upload(false));
        var wrong = assertThrows(BadRequestException.class, () -> send(workbook(row(1, "Subject", "Question")), false));
        assertTrue(wrong.getMessage().contains("Chapter"));
    }

    private QuestionBankDtos.ImportResult upload(boolean approve, String... rows) throws Exception {
        return send(workbook(HEADER + String.join("", rows)), approve);
    }

    private QuestionBankDtos.ImportResult send(byte[] file, boolean approve) {
        return importer.importSheet(new MockMultipartFile("file", file), approve,
                new AdminActor(UUID.randomUUID(), "admin"), "127.0.0.1");
    }

    private static String[] with(String[] row, int place, String value) {
        String[] copy = row.clone();
        copy[place] = value;
        return copy;
    }

    private static String row(int number, String... values) {
        StringBuilder xml = new StringBuilder("<row r='" + number + "'>");
        for (int i = 0; i < values.length; i++) {
            if (!values[i].isEmpty()) {
                xml.append(text((char) ('A' + i) + "" + number, values[i]));
            }
        }
        return xml.append("</row>").toString();
    }

    private static String text(String place, String value) {
        return "<c r='" + place + "' t='inlineStr'><is><t>" + value + "</t></is></c>";
    }

    /** A minimal workbook. Style 1 is a date and style 2 a percentage. */
    private static byte[] workbook(String rows) throws Exception {
        String main = "xmlns='http://schemas.openxmlformats.org/spreadsheetml/2006/main'";
        String rel = "http://schemas.openxmlformats.org/officeDocument/2006/relationships";
        String pkg = "http://schemas.openxmlformats.org/package/2006/relationships";
        String type = "application/vnd.openxmlformats-officedocument.spreadsheetml.";
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            String[][] parts = {
                {"[Content_Types].xml", "<Types xmlns='http://schemas.openxmlformats.org/package/2006/content-types'>"
                        + "<Default Extension='rels' ContentType='application/vnd.openxmlformats-package.relationships+xml'/>"
                        + "<Override PartName='/xl/workbook.xml' ContentType='" + type + "sheet.main+xml'/>"
                        + "<Override PartName='/xl/worksheets/sheet1.xml' ContentType='" + type + "worksheet+xml'/>"
                        + "<Override PartName='/xl/styles.xml' ContentType='" + type + "styles+xml'/></Types>"},
                {"_rels/.rels", "<Relationships xmlns='" + pkg + "'><Relationship Id='r1' Type='" + rel
                        + "/officeDocument' Target='xl/workbook.xml'/></Relationships>"},
                {"xl/workbook.xml", "<workbook " + main + " xmlns:r='" + rel
                        + "'><sheets><sheet name='Questions' sheetId='1' r:id='r1'/></sheets></workbook>"},
                {"xl/_rels/workbook.xml.rels", "<Relationships xmlns='" + pkg + "'><Relationship Id='r1' Type='" + rel
                        + "/worksheet' Target='worksheets/sheet1.xml'/><Relationship Id='r2' Type='" + rel
                        + "/styles' Target='styles.xml'/></Relationships>"},
                {"xl/styles.xml", "<styleSheet " + main + "><cellXfs count='3'><xf numFmtId='0'/><xf numFmtId='16'/>"
                        + "<xf numFmtId='10'/></cellXfs></styleSheet>"},
                {"xl/worksheets/sheet1.xml", "<worksheet " + main + "><sheetData>" + rows + "</sheetData></worksheet>"}
            };
            for (String[] part : parts) {
                zip.putNextEntry(new ZipEntry(part[0]));
                zip.write(part[1].getBytes(StandardCharsets.UTF_8));
            }
        }
        return out.toByteArray();
    }
}
