package com.bossai.admin.support;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * 轻量 OOXML(.xlsx) 生成器：离线环境未引入 EasyExcel/POI，直接输出单工作簿多 Sheet 的 SpreadsheetML。
 * 支持表头加粗、冻结首行、列宽估算、内联字符串与数值单元格。
 */
public final class XlsxWriter {

    private XlsxWriter() {
    }

    public static class Sheet {
        private final String name;
        private final List<String> headers;
        private final List<List<Object>> rows;

        public Sheet(String name, List<String> headers, List<List<Object>> rows) {
            this.name = name;
            this.headers = headers == null ? new ArrayList<>() : headers;
            this.rows = rows == null ? new ArrayList<>() : rows;
        }
    }

    public static Sheet sheet(String name, List<String> headers, List<List<Object>> rows) {
        return new Sheet(name, headers, rows);
    }

    public static byte[] write(List<Sheet> sheets) {
        if (sheets == null || sheets.isEmpty()) {
            sheets = new ArrayList<>();
            sheets.add(new Sheet("Sheet1", Arrays.asList("说明"), new ArrayList<>()));
        }
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream(4096);
            ZipOutputStream zip = new ZipOutputStream(bos);
            zip.setLevel(java.util.zip.Deflater.DEFAULT_COMPRESSION);

            put(zip, "[Content_Types].xml", contentTypes(sheets.size()));
            put(zip, "_rels/.rels", rootRels());
            put(zip, "xl/workbook.xml", workbook(sheets));
            put(zip, "xl/_rels/workbook.xml.rels", workbookRels(sheets.size()));
            put(zip, "xl/styles.xml", styles());
            for (int i = 0; i < sheets.size(); i++) {
                put(zip, "xl/worksheets/sheet" + (i + 1) + ".xml", worksheet(sheets.get(i)));
            }
            zip.finish();
            zip.close();
            return bos.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("generate xlsx failed: " + e.getMessage(), e);
        }
    }

    private static void put(ZipOutputStream zip, String name, String content) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(content.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    private static String contentTypes(int sheetCount) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>");
        sb.append("<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">");
        sb.append("<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>");
        sb.append("<Default Extension=\"xml\" ContentType=\"application/xml\"/>");
        sb.append("<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>");
        sb.append("<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>");
        for (int i = 1; i <= sheetCount; i++) {
            sb.append("<Override PartName=\"/xl/worksheets/sheet").append(i)
                    .append(".xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>");
        }
        sb.append("</Types>");
        return sb.toString();
    }

    private static String rootRels() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>"
                + "</Relationships>";
    }

    private static String workbook(List<Sheet> sheets) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>");
        sb.append("<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" ")
                .append("xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\"><sheets>");
        for (int i = 0; i < sheets.size(); i++) {
            String name = sanitizeSheetName(sheets.get(i).name, i + 1);
            sb.append("<sheet name=\"").append(escAttr(name)).append("\" sheetId=\"").append(i + 1)
                    .append("\" r:id=\"rId").append(i + 1).append("\"/>");
        }
        sb.append("</sheets></workbook>");
        return sb.toString();
    }

    private static String workbookRels(int sheetCount) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>");
        sb.append("<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">");
        for (int i = 1; i <= sheetCount; i++) {
            sb.append("<Relationship Id=\"rId").append(i)
                    .append("\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet")
                    .append(i).append(".xml\"/>");
        }
        sb.append("<Relationship Id=\"rId").append(sheetCount + 1)
                .append("\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>");
        sb.append("</Relationships>");
        return sb.toString();
    }

    private static String styles() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                + "<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">"
                + "<fonts count=\"2\">"
                + "<font><sz val=\"11\"/><name val=\"Calibri\"/></font>"
                + "<font><b/><sz val=\"11\"/><name val=\"Calibri\"/></font>"
                + "</fonts>"
                + "<fills count=\"2\"><fill><patternFill patternType=\"none\"/></fill><fill><patternFill patternType=\"gray125\"/></fill></fills>"
                + "<borders count=\"1\"><border><left/><right/><top/><bottom/><diagonal/></border></borders>"
                + "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>"
                + "<cellXfs count=\"2\">"
                + "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>"
                + "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyFont=\"1\"/>"
                + "</cellXfs>"
                + "</styleSheet>";
    }

    private static String worksheet(Sheet sheet) {
        List<String> headers = sheet.headers;
        List<List<Object>> rows = sheet.rows;
        int colCount = headers.size();
        for (List<Object> row : rows) {
            if (row != null && row.size() > colCount) {
                colCount = row.size();
            }
        }
        StringBuilder sb = new StringBuilder(2048);
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>");
        sb.append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">");
        sb.append("<sheetViews><sheetView workbookViewId=\"0\"><pane ySplit=\"1\" topLeftCell=\"A2\" activePane=\"bottomLeft\" state=\"frozen\"/></sheetView></sheetViews>");
        if (colCount > 0) {
            int[] widths = new int[colCount];
            for (int c = 0; c < colCount; c++) {
                widths[c] = c < headers.size() ? displayWidth(headers.get(c)) : 0;
            }
            for (List<Object> row : rows) {
                if (row == null) {
                    continue;
                }
                for (int c = 0; c < row.size(); c++) {
                    int w = displayWidth(row.get(c) == null ? "" : String.valueOf(row.get(c)));
                    if (w > widths[c]) {
                        widths[c] = w;
                    }
                }
            }
            sb.append("<cols>");
            for (int c = 0; c < colCount; c++) {
                int w = Math.max(10, Math.min(42, widths[c] + 2));
                sb.append("<col min=\"").append(c + 1).append("\" max=\"").append(c + 1)
                        .append("\" width=\"").append(w).append("\" customWidth=\"1\"/>");
            }
            sb.append("</cols>");
        }
        sb.append("<sheetData>");
        int rowNum = 1;
        if (!headers.isEmpty()) {
            sb.append("<row r=\"").append(rowNum).append("\">");
            for (int c = 0; c < headers.size(); c++) {
                sb.append("<c r=\"").append(cellRef(c, rowNum)).append("\" t=\"inlineStr\" s=\"1\"><is><t xml:space=\"preserve\">")
                        .append(escText(headers.get(c))).append("</t></is></c>");
            }
            sb.append("</row>");
            rowNum++;
        }
        for (List<Object> row : rows) {
            sb.append("<row r=\"").append(rowNum).append("\">");
            if (row != null) {
                for (int c = 0; c < row.size(); c++) {
                    Object v = row.get(c);
                    if (v == null) {
                        continue;
                    }
                    if (v instanceof Number && !(v instanceof Double && (((Double) v).isNaN() || ((Double) v).isInfinite()))
                            && !(v instanceof Float && (((Float) v).isNaN() || ((Float) v).isInfinite()))) {
                        sb.append("<c r=\"").append(cellRef(c, rowNum)).append("\"><v>")
                                .append(((Number) v).longValue() == ((Number) v).doubleValue()
                                        ? String.valueOf(((Number) v).longValue())
                                        : String.valueOf(((Number) v).doubleValue()))
                                .append("</v></c>");
                    } else {
                        sb.append("<c r=\"").append(cellRef(c, rowNum)).append("\" t=\"inlineStr\"><is><t xml:space=\"preserve\">")
                                .append(escText(String.valueOf(v))).append("</t></is></c>");
                    }
                }
            }
            sb.append("</row>");
            rowNum++;
        }
        sb.append("</sheetData></worksheet>");
        return sb.toString();
    }

    private static int displayWidth(String s) {
        if (s == null) {
            return 0;
        }
        int w = 0;
        for (int i = 0; i < s.length(); i++) {
            w += s.charAt(i) > 0x2E80 ? 2 : 1;
        }
        return w;
    }

    private static String cellRef(int col, int row) {
        StringBuilder ref = new StringBuilder();
        int c = col;
        while (c >= 0) {
            ref.insert(0, (char) ('A' + (c % 26)));
            c = c / 26 - 1;
        }
        return ref.append(row).toString();
    }

    private static String sanitizeSheetName(String raw, int index) {
        String s = raw == null ? "" : raw;
        s = s.replaceAll("[\\[\\]:*?/\\\\]", " ").trim();
        if (s.isEmpty()) {
            s = "Sheet" + index;
        }
        return s.length() > 31 ? s.substring(0, 31) : s;
    }

    private static String escText(String s) {
        if (s == null) {
            return "";
        }
        StringBuilder out = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '&') {
                out.append("&amp;");
            } else if (c == '<') {
                out.append("&lt;");
            } else if (c == '>') {
                out.append("&gt;");
            } else if (c == '"') {
                out.append("&quot;");
            } else if (c == '\t' || c == '\n' || c == '\r' || c >= 0x20) {
                if (c < 0xD800 || c > 0xDFFF) {
                    out.append(c);
                }
            }
        }
        return out.toString();
    }

    private static String escAttr(String s) {
        return escText(s).replace("'", "&apos;");
    }
}
