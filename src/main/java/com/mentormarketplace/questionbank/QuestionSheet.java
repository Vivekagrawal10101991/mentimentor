package com.mentormarketplace.questionbank;

import com.mentormarketplace.common.exception.BadRequestException;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.dhatim.fastexcel.reader.Cell;
import org.dhatim.fastexcel.reader.CellType;
import org.dhatim.fastexcel.reader.ReadableWorkbook;
import org.dhatim.fastexcel.reader.ReadingOptions;
import org.dhatim.fastexcel.reader.Row;

/** Reads the first sheet of an .xlsx file laid out like public/question-bank-template.xlsx. */
final class QuestionSheet {

    static final int MAX_ROWS = 5000;

    enum Column {
        SUBJECT("Subject", true),
        GRADE("Class or exam", false),
        CHAPTER("Chapter", true),
        TOPIC("Topic", false),
        SUBTOPIC("Subtopic", false),
        DIFFICULTY("Difficulty", true),
        QUESTION("Question", true),
        OPTION_A("Option A", true),
        OPTION_B("Option B", true),
        OPTION_C("Option C", false),
        OPTION_D("Option D", false),
        OPTION_E("Option E", false),
        OPTION_F("Option F", false),
        CORRECT("Correct option", true),
        ANSWER("Written answer", false),
        EXPLANATION("Explanation", false);

        static final List<Column> OPTIONS = List.of(OPTION_A, OPTION_B, OPTION_C, OPTION_D, OPTION_E, OPTION_F);

        final String title;
        private final boolean mustExist;

        Column(String title, boolean mustExist) {
            this.title = title;
            this.mustExist = mustExist;
        }
    }

    /** @param problem set when a cell could not be read; the row should then be left out */
    record SheetRow(int number, Map<Column, String> values, String problem) {
        String get(Column column) {
            return values.getOrDefault(column, "");
        }
    }

    /** Excel date formats contain day, month, year or hour letters outside quotes and brackets. */
    private static final Pattern QUOTED = Pattern.compile("\"[^\"]*\"|\\[[^]]*]|\\\\.");
    private static final Pattern DATE_LETTERS = Pattern.compile("[dmyhs]", Pattern.CASE_INSENSITIVE);

    private QuestionSheet() {
    }

    static List<SheetRow> read(InputStream in) {
        try (ReadableWorkbook book = new ReadableWorkbook(in, new ReadingOptions(true, true));
                Stream<Row> stream = book.getFirstSheet().openStream()) {
            Map<Column, Integer> places = null;
            List<SheetRow> rows = new ArrayList<>();
            for (Row row : (Iterable<Row>) stream::iterator) {
                if (places == null) {
                    places = findColumns(row);
                    continue;
                }
                SheetRow read = readRow(row, places);
                if (read.problem() != null || !read.values().isEmpty()) {
                    rows.add(read);
                }
                if (rows.size() > MAX_ROWS) {
                    throw new BadRequestException("Upload up to " + MAX_ROWS + " questions at a time");
                }
            }
            return rows;
        } catch (BadRequestException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            // The library reports a file that is not a workbook in several different ways.
            throw new BadRequestException("This file could not be opened. Save it as an Excel workbook (.xlsx)");
        }
    }

    private static Map<Column, Integer> findColumns(Row header) {
        Map<Column, Integer> places = new EnumMap<>(Column.class);
        for (int i = 0; i < header.getCellCount(); i++) {
            String title = plain(header.getCell(i)).replace("*", "").strip();
            for (Column column : Column.values()) {
                if (column.title.equalsIgnoreCase(title)) {
                    places.putIfAbsent(column, i);
                }
            }
        }
        List<String> missing = Stream.of(Column.values())
                .filter(c -> c.mustExist && !places.containsKey(c)).map(c -> c.title).toList();
        if (!missing.isEmpty()) {
            throw new BadRequestException("The first row must have the template's column names. Missing: "
                    + String.join(", ", missing));
        }
        return places;
    }

    private static SheetRow readRow(Row row, Map<Column, Integer> places) {
        Map<Column, String> values = new EnumMap<>(Column.class);
        String problem = null;
        for (Map.Entry<Column, Integer> place : places.entrySet()) {
            Cell cell = place.getValue() < row.getCellCount() ? row.getCell(place.getValue()) : null;
            if (cell == null) {
                continue;
            }
            if (cell.getType() == CellType.ERROR) {
                problem = place.getKey().title + " has an Excel error";
            } else if (isDate(cell)) {
                problem = "Excel changed " + place.getKey().title
                        + " into a date. Format the cell as Text and type it again";
            } else {
                String value = plain(cell);
                if (!value.isEmpty()) {
                    values.put(place.getKey(), value);
                }
            }
        }
        return new SheetRow(row.getRowNum(), values, problem);
    }

    /** 1/2 typed into a normal cell becomes a date, which would silently change the question. */
    private static boolean isDate(Cell cell) {
        String format = cell.getDataFormatString();
        return cell.getType() == CellType.NUMBER && format != null && !format.equalsIgnoreCase("General")
                && DATE_LETTERS.matcher(QUOTED.matcher(format).replaceAll("")).find();
    }

    private static String plain(Cell cell) {
        if (cell == null || cell.getType() == CellType.EMPTY) {
            return "";
        }
        String raw = cell.getType() == CellType.STRING ? cell.asString() : cell.getRawValue();
        if (cell.getType() == CellType.BOOLEAN) {
            return "1".equals(raw) || "true".equalsIgnoreCase(raw) ? "True" : "False";
        }
        if (cell.getType() == CellType.NUMBER) {
            // Excel keeps 15 digits and stores 0.3 as 0.30000000000000004.
            BigDecimal number = new BigDecimal(raw);
            String format = cell.getDataFormatString();
            if (format != null && format.contains("%")) {
                return tidy(number.movePointRight(2)) + "%";
            }
            return tidy(number);
        }
        return QuestionSaver.clean(raw);
    }

    private static String tidy(BigDecimal number) {
        BigDecimal rounded = number.round(new MathContext(15)).stripTrailingZeros();
        return rounded.toPlainString();
    }

    /** "B", "b", "A, C" and "A and C" as positions from 0, or null when it is something else. */
    static List<Integer> letters(String value) {
        String[] parts = value.strip().toUpperCase(Locale.ROOT).split("\\s*(?:,|;|&|/|\\bAND\\b)\\s*");
        List<Integer> places = new ArrayList<>();
        for (String part : parts) {
            if (part.length() != 1 || part.charAt(0) < 'A' || part.charAt(0) > 'F') {
                return null;
            }
            places.add(part.charAt(0) - 'A');
        }
        return places.stream().distinct().sorted().toList();
    }
}
