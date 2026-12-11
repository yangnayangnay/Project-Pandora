package com.pandora.backend.crm;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import org.springframework.core.io.ClassPathResource;

final class CrmOrderWorkbook {
    static final String CONTENT_TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    static final String FILENAME = "线上商城订单.xlsx";
    private static final String SHEET = "xl/worksheets/sheet1.xml";

    record Row(long customerId, String customerName, String membershipEndsOn, String membershipNotes,
               String customerPhone, String customerAddress, String recipient, String orderNumber,
               BigDecimal amount, BigDecimal paid, String status, String paymentStatus) {}
    record Export(List<Row> rows,int customerCount,int orderCount) {}

    private CrmOrderWorkbook() {}

    static byte[] write(List<Row> orders) throws IOException {
        if (orders.size() > 1_048_575) throw CrmService.invalid("订单超出 Excel 行数限制，请缩小筛选范围");
        var result = new ByteArrayOutputStream();
        try (var template = new ZipInputStream(new ClassPathResource("crm-order-export.xlsx").getInputStream());
             var workbook = new ZipOutputStream(result)) {
            for (ZipEntry entry; (entry = template.getNextEntry()) != null; ) {
                workbook.putNextEntry(new ZipEntry(entry.getName()));
                if (SHEET.equals(entry.getName()) && !orders.isEmpty()) {
                    writeSheet(workbook, new String(template.readAllBytes(), StandardCharsets.UTF_8), orders);
                } else {
                    template.transferTo(workbook);
                }
                workbook.closeEntry();
            }
        }
        return result.toByteArray();
    }

    private static void writeSheet(ZipOutputStream target, String sheet, List<Row> orders) throws IOException {
        int endOfData = sheet.indexOf("</sheetData>");
        if (endOfData < 0) throw new IOException("Missing order template worksheet rows");
        String dimensionPrefix="<dimension ref=\"A1:T";
        int dimensionStart=sheet.indexOf(dimensionPrefix);
        int dimensionEnd=dimensionStart<0?-1:sheet.indexOf("\"/>",dimensionStart);
        if (dimensionEnd<0) throw new IOException("Missing order template worksheet dimensions");
        String sizedSheet=sheet.substring(0,dimensionStart)+dimensionPrefix+(orders.size()+1)
                +sheet.substring(dimensionEnd);
        endOfData=sizedSheet.indexOf("</sheetData>");
        target.write(sizedSheet.substring(0, endOfData).getBytes(StandardCharsets.UTF_8));
        int line = 2;
        for (Row order : orders) {
            var cells = new StringBuilder();
            cells.append("<row r=\"").append(line).append("\" ht=\"30\" customHeight=\"1\">");
            number(cells,"A",line,BigDecimal.valueOf(line - 1L));
            text(cells,"B",line,order.customerName());
            text(cells,"C",line,order.membershipEndsOn());
            text(cells,"D",line,order.membershipNotes());
            text(cells,"I",line,order.recipient());
            text(cells,"J",line,order.customerPhone());
            text(cells,"K",line,order.customerAddress());
            text(cells,"H",line,order.orderNumber());
            number(cells,"P",line,order.amount());
            number(cells,"Q",line,order.paid());
            text(cells,"R",line,order.status());
            text(cells,"T",line,order.paymentStatus());
            cells.append("</row>");
            target.write(cells.toString().getBytes(StandardCharsets.UTF_8));
            line++;
        }
        target.write(sizedSheet.substring(endOfData).getBytes(StandardCharsets.UTF_8));
    }

    private static void number(StringBuilder out, String column, int row, BigDecimal value) {
        if (value == null) return;
        out.append("<c r=\"").append(column).append(row).append("\" s=\"2\"><v>")
                .append(value.toPlainString()).append("</v></c>");
    }

    private static void text(StringBuilder out, String column, int row, String value) {
        if (value == null || value.isEmpty()) return;
        out.append("<c r=\"").append(column).append(row)
                .append("\" s=\"2\" t=\"inlineStr\"><is><t xml:space=\"preserve\">");
        value.codePoints().forEach(code -> {
            switch (code) {
                case '&' -> out.append("&amp;");
                case '<' -> out.append("&lt;");
                case '>' -> out.append("&gt;");
                default -> {
                    if (code == 9 || code == 10 || code == 13 || code >= 32 && code <= 0xd7ff
                            || code >= 0xe000 && code <= 0xfffd || code >= 0x10000) {
                        out.appendCodePoint(code);
                    }
                }
            }
        });
        out.append("</t></is></c>");
    }
}
