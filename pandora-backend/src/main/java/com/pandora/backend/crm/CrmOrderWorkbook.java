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
    static final String FILENAME = "客户档案与商城订单.xlsx";
    private static final String SHEET = "xl/worksheets/sheet1.xml";

    record Row(String nickname, String membershipEndsOn, String remarks, BigDecimal saved,
               BigDecimal activityCount, BigDecimal missedCount, String orderNumber, String recipient,
               String recipientPhone, String recipientAddress, String transactionNo, String carrier,
               String trackingNo, String productInfo, BigDecimal amount, BigDecimal paid, String status,
               String orderedAt, String paymentStatus, String association) {}
    record Export(List<Row> rows,int linkedCount,int mallOnlyCount,int customerOnlyCount,int orderCount) {
        int customerCount() { return linkedCount + customerOnlyCount; }
        int personCount() { return customerCount() + mallOnlyCount; }
    }

    private CrmOrderWorkbook() {}

    static byte[] write(List<Row> orders) throws IOException {
        if (orders.size() > 1_048_575) throw CrmService.invalid("订单超出 Excel 行数限制，请缩小筛选范围");
        var result = new ByteArrayOutputStream();
        try (var template = new ZipInputStream(new ClassPathResource("crm-order-export.xlsx").getInputStream());
             var workbook = new ZipOutputStream(result)) {
            for (ZipEntry entry; (entry = template.getNextEntry()) != null; ) {
                workbook.putNextEntry(new ZipEntry(entry.getName()));
                if ("xl/sharedStrings.xml".equals(entry.getName())) {
                    var strings = new String(template.readAllBytes(), StandardCharsets.UTF_8);
                    workbook.write(strings.replace("会员备注","客户备注").getBytes(StandardCharsets.UTF_8));
                } else if (SHEET.equals(entry.getName())) {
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
        String range = "A1:U" + (orders.size()+1);
        int headerEnd = sheet.indexOf("</row>");
        int cols = sheet.indexOf("<cols>");
        if (cols < 0 || headerEnd < cols || !sheet.contains("A1:T1") || !sheet.contains("</sheetData>"))
            throw new IOException("Unexpected order template");
        int[] widths = {9,20,16,42,20,16,16,27,16,19,42,27,18,27,36,15,15,16,23,16,17};
        var columns = new StringBuilder("<cols>");
        for (int i=1;i<=widths.length;i++) {
            columns.append("<col min=\"").append(i).append("\" max=\"").append(i)
                    .append("\" width=\"").append(widths[i-1]).append("\" customWidth=\"1\"/>");
        }
        String sizedSheet = sheet.substring(0,cols).replace("A1:T1",range) + columns
                + sheet.substring(sheet.indexOf("</cols>"),headerEnd).replace("spans=\"1:20\"","spans=\"1:21\"")
                + "<c r=\"U1\" s=\"1\" t=\"inlineStr\"><is><t>关联状态</t></is></c>"
                + sheet.substring(headerEnd).replace("</sheetData>","</sheetData><autoFilter ref=\""+range+"\"/>");
        int endOfData = sizedSheet.indexOf("</sheetData>");
        target.write(sizedSheet.substring(0, endOfData).getBytes(StandardCharsets.UTF_8));
        int line = 2;
        for (Row order : orders) {
            var cells = new StringBuilder();
            cells.append("<row r=\"").append(line).append("\" ht=\"30\" customHeight=\"1\">");
            number(cells,"A",line,BigDecimal.valueOf(line - 1L));
            text(cells,"B",line,order.nickname());
            text(cells,"C",line,order.membershipEndsOn());
            text(cells,"D",line,order.remarks());
            number(cells,"E",line,order.saved());
            number(cells,"F",line,order.activityCount());
            number(cells,"G",line,order.missedCount());
            text(cells,"H",line,order.orderNumber());
            text(cells,"I",line,order.recipient());
            text(cells,"J",line,order.recipientPhone());
            text(cells,"K",line,order.recipientAddress());
            text(cells,"L",line,order.transactionNo());
            text(cells,"M",line,order.carrier());
            text(cells,"N",line,order.trackingNo());
            text(cells,"O",line,order.productInfo());
            number(cells,"P",line,order.amount());
            number(cells,"Q",line,order.paid());
            text(cells,"R",line,order.status());
            text(cells,"S",line,order.orderedAt());
            text(cells,"T",line,order.paymentStatus());
            text(cells,"U",line,order.association());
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
