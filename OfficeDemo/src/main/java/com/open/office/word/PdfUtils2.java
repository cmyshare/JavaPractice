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
import com.itextpdf.layout.Document;
import com.itextpdf.layout.borders.Border;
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
 * PDF 复杂模板填充方案二：模板页当背景 + 代码生成表格（对应博客文章中 PdfPTable 方案，这里用 iText7 的 Table 等价实现）
 * <p>
 * 与 {@link PdfUtils} 的区别：
 * PdfUtils 是在模板原有表格域上按行高复制域、补画线条，行数受页面空间限制；
 * 本类不再复用模板里的表格域，而是先填好模板并扁平化，再把整页当作背景图铺回新文档，
 * 表格由 iText 的 Table 从模板表格首行位置开始逐行生成，数据行多时自动分页。
 *
 * @author CmyShare
 * @date 2026/12/13
 */
public class PdfUtils2 {

    /** PDF复杂模板路径 */
    private static final String TEMPLATE_PATH = "D:\\Developer\\AICommonSave\\JavaPractice\\OfficeDemo\\src\\main\\java\\com\\open\\office\\word\\PDF模板.pdf";
    /** 填充后输出的PDF路径 */
    private static final String OUTPUT_PATH = "D:\\Developer\\AICommonSave\\JavaPractice\\OfficeDemo\\src\\main\\java\\com\\open\\office\\word\\PDF模板_填充结果2.pdf";
    /** 签名图片地址（支持 http/https URL 或本地文件路径） */
    private static final String SIGNATURE_URL = "https://cad-website.oss-cn-beijing.aliyuncs.com/upload/seo/11/20250606/5d0608656f943f6eaecd9b2cce4eb7bf.png";
    /** 中文字体，必须使用支持中文的字体，否则填充中文会乱码 */
    private static final String FONT_PATH = "C:\\Windows\\Fonts\\simsun.ttc,0";
    /** 表单字体大小 */
    private static final float FONT_SIZE = 9f;

    /** 表格行高（pt），与模板表格行高一致 */
    private static final float TABLE_ROW_HEIGHT = 31.44f;
    /** 表格第一行顶部Y坐标（pt）：模板第一行底部 459.25 + 行高 31.44 */
    private static final float TABLE_TOP_Y = 490.69f;
    /** 表格左侧X坐标（pt），与模板表格左边线对齐 */
    private static final float TABLE_LEFT = 50.46f;
    /** 表格总宽度（pt），与模板表格左右边线距离一致 */
    private static final float TABLE_WIDTH = 482.5f;
    /** 表格列宽（pt），由模板竖线X坐标相减得到 */
    private static final float[] TABLE_COL_WIDTHS = {128.90f, 100.11f, 115.16f, 138.33f};
    /** 表格列对应的数据key，顺序与列宽一致 */
    private static final List<String> TABLE_KEYS = Arrays.asList("worktime1", "company1", "post1", "workcontent1");
    /** 表格表头，仅在自动翻页后的新页重复（首页用模板自带的表头） */
    private static final List<String> TABLE_HEADERS = Arrays.asList("工作时间", "公司名称", "工作岗位", "工作职责");
    /** 普通页的上、下边距（pt），表格自动翻页后的页边距 */
    private static final float PAGE_TOP_MARGIN = 50f;
    private static final float PAGE_BOTTOM_MARGIN = 50f;
    /** 表格线宽（pt），与模板表格线一致 */
    private static final float TABLE_LINE_WIDTH = 0.96f;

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
     * 分两个阶段：
     * 1、PdfStamper 等价阶段：填充模板文本域和签名图片，扁平化后把整份模板转成内存字节；
     * 2、背景+表格阶段：把模板页作为背景图铺到新文档，再用 Table 生成数据表格。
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

        // 阶段1：填充模板并扁平化，得到不含表单域的模板字节
        byte[] templateBytes = fillTemplate(templatePath, baseInfo, signatureUrl);

        // 阶段2：模板页当背景，代码生成表格
        PdfDocument outPdf = new PdfDocument(new PdfWriter(outputPath));
        try {
            PdfDocument templatePdf = new PdfDocument(new PdfReader(new ByteArrayInputStream(templateBytes)));
            PdfPage templatePage = templatePdf.getPage(1);
            Rectangle pageSize = templatePage.getPageSize();
            // 把填好的模板页转成 FormXObject，作为背景铺到新页面
            PdfFormXObject background = templatePage.copyAsFormXObject(outPdf);
            PdfPage page = outPdf.addNewPage(new PageSize(pageSize.getWidth(), pageSize.getHeight()));
            new PdfCanvas(page).addXObjectFittedIntoRectangle(background,
                    new Rectangle(0, 0, pageSize.getWidth(), pageSize.getHeight()));
            templatePdf.close();

            PdfFont font = createFont();
            Document document = new Document(outPdf);
            // 左、右、下边距与模板表格边线对齐，上边距用常规值
            document.setMargins(PAGE_TOP_MARGIN,
                    pageSize.getWidth() - TABLE_LEFT - TABLE_WIDTH,
                    PAGE_BOTTOM_MARGIN, TABLE_LEFT);
            // 用空白占位把表格下推到模板表格第一行的位置，翻页后占位不再重复，表格从新页顶部继续
            float spacerHeight = pageSize.getHeight() - PAGE_TOP_MARGIN - TABLE_TOP_Y;
            if (spacerHeight > 0) {
                document.add(createSpacer(spacerHeight));
            }
            document.add(createDataTable(workList, font));
            document.close();
        } finally {
            outPdf.close();
        }
        return outputPath;
    }

    /**
     * 阶段1：填充模板文本域、签名图片，然后扁平化，返回模板文件字节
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
     * 阶段2：用 iText7 的 Table 生成数据表格
     * <p>
     * 模板表头是静态内容，所以这里只生成数据行；数据行多到超出一页时，
     * iText 会自动换页并沿用同一套边距，表格从新页顶部继续排版。
     */
    private static Table createDataTable(List<Map<String, Object>> tableDataList, PdfFont font) {
        Table table = new Table(UnitValue.createPointArray(TABLE_COL_WIDTHS));
        table.setWidth(TABLE_WIDTH);
        table.setHorizontalAlignment(HorizontalAlignment.LEFT);
        table.setMargin(0);
        // 表头只在翻页后的新页重复，首页沿用模板自带表头，避免重复
        for (String header : TABLE_HEADERS) {
            table.addHeaderCell(createCell(header, font));
        }
        table.setSkipFirstHeader(true);

        for (Map<String, Object> rowData : tableDataList) {
            for (String key : TABLE_KEYS) {
                Object cellValue = rowData.get(key);
                table.addCell(createCell(cellValue == null ? "" : cellValue.toString(), font));
            }
        }
        return table;
    }

    /**
     * 创建空白占位表格：无边框、固定高度，用于把后面的表格推到模板表格首行的位置
     */
    private static Table createSpacer(float height) {
        Table spacer = new Table(UnitValue.createPointArray(new float[]{TABLE_WIDTH}));
        spacer.setWidth(TABLE_WIDTH);
        spacer.setMargin(0);
        spacer.addCell(new Cell().setHeight(height).setBorder(Border.NO_BORDER).setPadding(0));
        return spacer;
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
