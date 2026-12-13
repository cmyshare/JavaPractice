package com.open.office.word;

import com.itextpdf.forms.PdfAcroForm;
import com.itextpdf.forms.fields.PdfFormField;
import com.itextpdf.io.font.PdfEncodings;
import com.itextpdf.io.image.ImageData;
import com.itextpdf.io.image.ImageDataFactory;
import com.itextpdf.kernel.font.PdfFont;
import com.itextpdf.kernel.font.PdfFontFactory;
import com.itextpdf.kernel.geom.PageSize;
import com.itextpdf.kernel.geom.Rectangle;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfPage;
import com.itextpdf.kernel.pdf.PdfReader;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.kernel.pdf.canvas.PdfCanvas;
import com.itextpdf.kernel.pdf.xobject.PdfFormXObject;
import com.itextpdf.kernel.utils.PdfMerger;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.borders.SolidBorder;
import com.itextpdf.layout.element.Cell;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.element.Table;
import com.itextpdf.layout.properties.HorizontalAlignment;
import com.itextpdf.layout.properties.UnitValue;
import com.itextpdf.layout.properties.VerticalAlignment;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * PDF 复杂模板填充方案三：主子结构拆成两份 PDF，再物理拼接（对应掘金《基于 ITextPdf 生成开票信息预览 pdf 文件》，
 * 原文用 iText5 的 PdfStamper + PdfPTable + PdfCopy，这里用 iText7 的 PdfAcroForm + Table + PdfMerger 等价实现）
 * <p>
 * 与 {@link PdfUtils}、{@link PdfUtils2} 的区别：
 * PdfUtils 在模板原有表格域上复制域补线条，PdfUtils2 把模板页当背景再排版表格；
 * 本类的主表（固定信息）和子表（工作履历）始终是两份独立 PDF，最后才合并：
 * 子表 PDF 的第 1 页用 PdfFormXObject 叠加到模板页的表格区域，超出首页容量的行单独成文并追加为新页。
 *
 * @author CmyShare
 * @date 2026/12/13
 */
public class PdfUtils3 {

    /** PDF复杂模板路径 */
    private static final String TEMPLATE_PATH = "D:\\Developer\\AICommonSave\\JavaPractice\\OfficeDemo\\src\\main\\java\\com\\open\\office\\word\\PDF模板.pdf";
    /** 填充后输出的PDF路径 */
    private static final String OUTPUT_PATH = "D:\\Developer\\AICommonSave\\JavaPractice\\OfficeDemo\\src\\main\\java\\com\\open\\office\\word\\PDF模板_填充结果3.pdf";
    /** 签名图片地址（支持 http/https URL 或本地文件路径） */
    private static final String SIGNATURE_URL = "https://cad-website.oss-cn-beijing.aliyuncs.com/upload/seo/11/20250606/5d0608656f943f6eaecd9b2cce4eb7bf.png";
    /** 中文字体，必须使用支持中文的字体，否则填充中文会乱码 */
    private static final String FONT_PATH = "C:\\Windows\\Fonts\\simsun.ttc,0";
    /** 表单字体大小 */
    private static final float FONT_SIZE = 9f;

    /** 模板表格数据首行的顶部 Y 坐标（取自模板第一行表格域的顶部） */
    private static final float TABLE_DATA_TOP_Y = 490.69f;
    /** 模板表格左边线 X 坐标 */
    private static final float TABLE_LEFT = 50.46f;
    /** 模板表格总宽度 */
    private static final float TABLE_WIDTH = 482.5f;
    /** 表格列宽（取自模板四条竖线的间距） */
    private static final float[] TABLE_COL_WIDTHS = {128.90f, 100.11f, 115.16f, 138.33f};
    /** 表格行高（pt），与模板表格行高一致 */
    private static final float TABLE_ROW_HEIGHT = 31.44f;
    /** 表格线宽（pt），与模板表格线一致 */
    private static final float TABLE_LINE_WIDTH = 0.96f;
    /** 续页的上边距（pt） */
    private static final float PAGE_TOP_MARGIN = 50f;
    /** 页面的下边距（pt） */
    private static final float PAGE_BOTTOM_MARGIN = 50f;

    /** 表格列对应的数据key，顺序与列宽一致 */
    private static final List<String> TABLE_KEYS = Arrays.asList("worktime1", "company1", "post1", "workcontent1");
    /** 表格表头 */
    private static final List<String> TABLE_HEADERS = Arrays.asList("工作时间", "公司名称", "工作岗位", "工作职责");

    public static void main(String[] args) throws IOException {
        // 1、基本信息
        Map<String, String> baseInfo = new LinkedHashMap<>();
        baseInfo.put("name1", "cmyshare");
        baseInfo.put("sex1", "男");
        baseInfo.put("age1", "29");
        baseInfo.put("from1", "重庆");

        // 2、工作履历表格数据：工作时间、公司名称、工作岗位、工作职责
        List<Map<String, Object>> workList = new ArrayList<>();
        Map<String, Object> map1 = new HashMap<>();
        map1.put("worktime1", "2022.6-2023.4");
        map1.put("company1", "测试公司1");
        map1.put("post1", "java开发");
        map1.put("workcontent1", "软件开发");
        workList.add(map1);
        Map<String, Object> map2 = new HashMap<>();
        map2.put("worktime1", "2023.5-2026.3");
        map2.put("company1", "测试公司2");
        map2.put("post1", "java开发");
        map2.put("workcontent1", "软件开发");
        workList.add(map2);
        Map<String, Object> map3 = new HashMap<>();
        map3.put("worktime1", "2026.6-至今");
        map3.put("company1", "测试公司3");
        map3.put("post1", "java开发");
        map3.put("workcontent1", "软件开发");
        workList.add(map3);

        String outputPath = fillComplexTemplate(TEMPLATE_PATH, OUTPUT_PATH, baseInfo, workList, SIGNATURE_URL);
        System.out.println("PDF填充完成：" + outputPath);
    }

    /**
     * 方法1：根据PDF复杂模板（文本域、签名域、表格区域）填充数据并导出pdf文件
     * <p>
     * 主子结构拆分成两份 PDF 再合并：
     * 1、主表（固定信息）：填充模板域与签名图片，扁平化后得到 PDF A；
     * 2、子表（工作履历）：用 Table 单独生成 PDF B；首页部分不画表头，接在模板表格下方，
     * 超出首页容量的行再单独生成带表头的 PDF C；
     * 3、合并：子表 PDF 第 1 页作为 FormXObject 叠加到模板页的表格区域，得到完整的第 1 页；
     * 超出首页容量的行再单独生成带表头的 PDF C，并用 PdfMerger 把它的页面追加到文档末尾。
     *
     * @param templatePath 模板路径
     * @param outputPath   输出路径
     * @param baseInfo     文本域数据，key为PDF中的字段名
     * @param workList     表格数据，每行以模板第一行字段名（worktime1、company1、post1、workcontent1）为 key
     * @param signatureUrl 签名图片地址（http/https URL 或本地文件路径）
     * @return 输出文件路径
     */
    public static String fillComplexTemplate(String templatePath, String outputPath,
                                             Map<String, String> baseInfo, List<Map<String, Object>> workList,
                                             String signatureUrl) throws IOException {
        File parentDir = new File(outputPath).getParentFile();
        if (parentDir != null && !parentDir.exists()) {
            parentDir.mkdirs();
        }

        Rectangle pageSize = readTemplatePageSize(templatePath);
        float pageWidth = pageSize.getWidth();
        float pageHeight = pageSize.getHeight();

        // 1、PDF A：填充模板主表
        byte[] mainPdf = fillTemplate(templatePath, baseInfo, signatureUrl);
        if (workList.isEmpty()) {
            Files.write(Paths.get(outputPath), mainPdf);
            return outputPath;
        }

        // 2、PDF B：接在模板表格下方的数据行（首页不画表头，沿用模板表头）
        // 首页可容纳的行数按实际排版结果校验：行高含边框，估算值可能偏大，超出则逐行回退
        int splitIndex = Math.min(
                Math.max(1, (int) Math.floor((TABLE_DATA_TOP_Y - PAGE_BOTTOM_MARGIN) / TABLE_ROW_HEIGHT)),
                workList.size());
        byte[] firstTablePdf = createTablePdf(pageWidth, pageHeight,
                workList.subList(0, splitIndex), TABLE_DATA_TOP_Y, false);
        while (splitIndex > 1 && countPages(firstTablePdf) > 1) {
            splitIndex--;
            firstTablePdf = createTablePdf(pageWidth, pageHeight,
                    workList.subList(0, splitIndex), TABLE_DATA_TOP_Y, false);
        }

        // 3、PDF C：超出首页容量的数据行，自带表头，从新页顶部开始排版
        byte[] restTablePdf = null;
        if (splitIndex < workList.size()) {
            restTablePdf = createTablePdf(pageWidth, pageHeight,
                    workList.subList(splitIndex, workList.size()), pageHeight - PAGE_TOP_MARGIN, true);
        }

        // 4、合并：先把子表首页内容叠加到模板页，再把溢出页物理拼接到后面
        byte[] overlaidPdf = overlayOnTemplate(mainPdf, firstTablePdf);
        byte[] mergedPdf = restTablePdf == null
                ? overlaidPdf
                : mergePdfs(Arrays.asList(overlaidPdf, restTablePdf));

        // 5、写出最终文件
        Files.write(Paths.get(outputPath), mergedPdf);
        return outputPath;
    }

    /**
     * 读取模板页尺寸，保证子表 PDF 与模板页大小一致
     */
    private static Rectangle readTemplatePageSize(String templatePath) throws IOException {
        PdfDocument templatePdf = new PdfDocument(new PdfReader(templatePath));
        try {
            return templatePdf.getPage(1).getPageSize();
        } finally {
            templatePdf.close();
        }
    }

    /**
     * 统计 PDF 的页数，用于校验子表首页段是否溢出到第 2 页
     */
    private static int countPages(byte[] pdfBytes) throws IOException {
        PdfDocument pdf = new PdfDocument(new PdfReader(new ByteArrayInputStream(pdfBytes)));
        try {
            return pdf.getNumberOfPages();
        } finally {
            pdf.close();
        }
    }

    /**
     * 生成 PDF A：填充模板文本域、签名图片，然后扁平化，返回字节
     */
    private static byte[] fillTemplate(String templatePath, Map<String, String> baseInfo,
                                       String signatureUrl) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        PdfDocument pdf = new PdfDocument(new PdfReader(templatePath), new PdfWriter(bos));
        try {
            PdfAcroForm form = PdfAcroForm.getAcroForm(pdf, true);
            PdfPage page = pdf.getPage(1);
            PdfFont font = createFont();

            // 1、填充普通文本域
            fillTextFields(form, baseInfo, font);

            // 2、填充签名域（签名域不能直接赋值图片，先移除域，再在原位置绘制签名图片）
            fillSignature(form, page, "LOGO", signatureUrl, pdf);

            // 3、扁平化，模板域变成普通页面内容
            form.flattenFields();
        } finally {
            pdf.close();
        }
        return bos.toByteArray();
    }

    /**
     * 填充普通文本域
     */
    private static void fillTextFields(PdfAcroForm form, Map<String, String> data, PdfFont font) {
        for (Map.Entry<String, String> entry : data.entrySet()) {
            PdfFormField field = form.getField(entry.getKey());
            if (field == null) {
                System.out.println("未找到文本域：" + entry.getKey());
                continue;
            }
            // 指定中文字体和字号，iText会同步生成域的外观流
            field.setValue(entry.getValue(), font, FONT_SIZE);
        }
    }

    /**
     * 填充签名域：把签名图片绘制到签名域所在位置
     */
    private static void fillSignature(PdfAcroForm form, PdfPage page, String fieldName,
                                      String imageUrl, PdfDocument pdf) {
        PdfFormField signatureField = form.getField(fieldName);
        if (signatureField == null || signatureField.getWidgets().isEmpty()) {
            System.out.println("未找到签名域：" + fieldName);
            return;
        }
        Rectangle signRect = signatureField.getWidgets().get(0).getRectangle().toRectangle();
        // 签名域本身不能直接承载图片，移除后在原位置绘制签名图片
        form.removeField(fieldName);

        byte[] imageBytes = loadImageBytes(imageUrl);
        if (imageBytes == null) {
            return;
        }
        ImageData imageData = ImageDataFactory.create(imageBytes);
        new PdfCanvas(page.newContentStreamAfter(), page.getResources(), pdf)
                .addImageFittedIntoRectangle(imageData, signRect, false);
    }

    /**
     * 生成一份只包含表格的 PDF
     *
     * @param pageWidth  页面宽度
     * @param pageHeight 页面高度
     * @param tableData  表格数据行
     * @param tableTopY  表格顶部在页面中的 Y 坐标
     * @param withHeader 是否绘制表头（接在模板表格下方时由模板自带表头）
     */
    private static byte[] createTablePdf(float pageWidth, float pageHeight, List<Map<String, Object>> tableData,
                                         float tableTopY, boolean withHeader) throws IOException {
        // PdfFont 不能跨 PdfDocument 复用，每份 PDF 单独创建
        PdfFont font = createFont();
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        // 文档第一次 add 时会自动创建首页，不要先手动 newPage，否则会多出一张空白页
        Document document = new Document(new PdfDocument(new PdfWriter(bos)),
                new PageSize(pageWidth, pageHeight));
        // 通过边距控制表格位置：上边距 = 页高 - 表格顶部 Y，左右边距与模板表格边线对齐
        document.setMargins(pageHeight - tableTopY,
                pageWidth - TABLE_LEFT - TABLE_WIDTH,
                PAGE_BOTTOM_MARGIN, TABLE_LEFT);
        document.add(createDataTable(tableData, font, withHeader));
        // Document.close() 会同时关闭内部的 PdfDocument
        document.close();
        return bos.toByteArray();
    }

    /**
     * 用 iText7 的 Table 生成表格：可选的表头行 + 数据行
     */
    private static Table createDataTable(List<Map<String, Object>> tableDataList, PdfFont font, boolean withHeader) {
        Table table = new Table(UnitValue.createPointArray(TABLE_COL_WIDTHS));
        table.setWidth(TABLE_WIDTH);
        table.setHorizontalAlignment(HorizontalAlignment.LEFT);
        table.setMargin(0);

        if (withHeader) {
            for (String header : TABLE_HEADERS) {
                table.addHeaderCell(createCell(header, font));
            }
        }
        for (Map<String, Object> rowData : tableDataList) {
            for (String key : TABLE_KEYS) {
                Object cellValue = rowData.get(key);
                table.addCell(createCell(cellValue == null ? "" : cellValue.toString(), font));
            }
        }
        return table;
    }

    /**
     * 创建与模板风格一致的单元格：固定行高、黑色细边框、垂直居中
     */
    private static Cell createCell(String value, PdfFont font) {
        Cell cell = new Cell()
                .add(new Paragraph(value).setFont(font).setFontSize(FONT_SIZE))
                .setHeight(TABLE_ROW_HEIGHT)
                .setBorder(new SolidBorder(TABLE_LINE_WIDTH))
                .setVerticalAlignment(VerticalAlignment.MIDDLE)
                .setHorizontalAlignment(HorizontalAlignment.CENTER)
                .setPadding(0);
        // 单元格不跨页拆分，避免翻页时出现半截空行
        cell.setKeepTogether(true);
        return cell;
    }

    /**
     * 把子表 PDF 的第 1 页整体叠加到模板页上：子表按模板表格坐标生成，
     * 叠加后数据正好落在模板表格区域内，列线与模板表头对齐
     */
    private static byte[] overlayOnTemplate(byte[] mainPdf, byte[] firstTablePdf) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        PdfDocument out = new PdfDocument(new PdfReader(new ByteArrayInputStream(mainPdf)), new PdfWriter(bos));
        PdfDocument tablePdf = new PdfDocument(new PdfReader(new ByteArrayInputStream(firstTablePdf)));
        try {
            PdfPage page1 = out.getPage(1);
            PdfFormXObject overlay = tablePdf.getPage(1).copyAsFormXObject(out);
            new PdfCanvas(page1.newContentStreamAfter(), page1.getResources(), out)
                    .addXObject(overlay, 0, 0);
        } finally {
            tablePdf.close();
            out.close();
        }
        return bos.toByteArray();
    }

    /**
     * 物理拼接：对应 iText5 的 PdfCopy，按页序把多份 PDF 依次合并
     */
    private static byte[] mergePdfs(List<byte[]> pdfBytesList) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        PdfDocument mergedPdf = new PdfDocument(new PdfWriter(bos));
        // PdfMerger 关闭时会同时关闭目标文档
        PdfMerger merger = new PdfMerger(mergedPdf);
        for (byte[] bytes : pdfBytesList) {
            PdfDocument sourcePdf = new PdfDocument(new PdfReader(new ByteArrayInputStream(bytes)));
            merger.merge(sourcePdf, 1, sourcePdf.getNumberOfPages());
            sourcePdf.close();
        }
        merger.close();
        return bos.toByteArray();
    }

    /**
     * 创建支持中文的字体：Identity-H 编码 + 嵌入字体
     */
    private static PdfFont createFont() throws IOException {
        return PdfFontFactory.createFont(FONT_PATH, PdfEncodings.IDENTITY_H,
                PdfFontFactory.EmbeddingStrategy.PREFER_EMBEDDED);
    }

    /**
     * 读取签名图片：支持 http/https URL 和本地文件，读取失败返回 null
     */
    private static byte[] loadImageBytes(String urlOrPath) {
        try {
            if (urlOrPath.startsWith("http://") || urlOrPath.startsWith("https://")) {
                try (InputStream in = new URL(urlOrPath).openStream()) {
                    ByteArrayOutputStream bos = new ByteArrayOutputStream();
                    byte[] buffer = new byte[8192];
                    int len;
                    while ((len = in.read(buffer)) != -1) {
                        bos.write(buffer, 0, len);
                    }
                    return bos.toByteArray();
                }
            }
            return Files.readAllBytes(Paths.get(urlOrPath));
        } catch (IOException e) {
            System.out.println("签名图片读取失败：" + e.getMessage());
            return null;
        }
    }
}
