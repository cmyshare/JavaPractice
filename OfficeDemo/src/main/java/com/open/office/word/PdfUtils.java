package com.open.office.word;

import com.itextpdf.forms.PdfAcroForm;
import com.itextpdf.forms.fields.PdfFormField;
import com.itextpdf.forms.fields.PdfTextFormField;
import com.itextpdf.io.font.PdfEncodings;
import com.itextpdf.io.image.ImageData;
import com.itextpdf.io.image.ImageDataFactory;
import com.itextpdf.kernel.font.PdfFont;
import com.itextpdf.kernel.font.PdfFontFactory;
import com.itextpdf.kernel.geom.Rectangle;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfPage;
import com.itextpdf.kernel.pdf.PdfReader;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.kernel.pdf.canvas.PdfCanvas;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.*;

/**
 * @author CmyShare
 * @date 2026/12/13
 */
public class PdfUtils {

    /** PDF复杂模板路径 */
    private static final String TEMPLATE_PATH = "D:\\Developer\\AICommonSave\\JavaPractice\\OfficeDemo\\src\\main\\java\\com\\open\\office\\word\\PDF模板.pdf";
    /** 填充后输出的PDF路径 */
    private static final String OUTPUT_PATH = "D:\\Developer\\AICommonSave\\JavaPractice\\OfficeDemo\\src\\main\\java\\com\\open\\office\\word\\PDF模板_填充结果.pdf";
    /** 签名图片地址（支持 http/https URL 或本地文件路径） */
    private static final String SIGNATURE_URL = "https://cad-website.oss-cn-beijing.aliyuncs.com/upload/seo/11/20250606/5d0608656f943f6eaecd9b2cce4eb7bf.png";
    /** 中文字体，必须使用支持中文的字体，否则填充中文会乱码 */
    private static final String FONT_PATH = "C:\\Windows\\Fonts\\simsun.ttc,0";
    /** 表单字体大小 */
    private static final float FONT_SIZE = 9f;
    /** 模板表格行高（pt） */
    private static final float TABLE_ROW_HEIGHT = 31.44f;
    /** 模板表格第一行底部Y坐标（pt） */
    private static final float TABLE_FIRST_BOTTOM = 459.25f;
    /** 模板表格竖向分隔线X坐标（pt），与模板原生表格线对齐 */
    private static final float[] TABLE_LINE_X = {50.46f, 179.36f, 279.47f, 394.63f, 532.96f};

    public static void main(String[] args) throws IOException {
        // 1、基本信息
        Map<String, String> baseInfo = new LinkedHashMap<>();
        baseInfo.put("name1", "cmyshare");
        baseInfo.put("sex1", "男");
        baseInfo.put("age1", "29");
        baseInfo.put("from1", "重庆");

        // 2、工作履历表格数据：工作时间、公司名称、工作岗位、工作职责
        List<Map<String,Object>> workList = new ArrayList<>();
        Map<String,Object> map1 = new HashMap<>();
        map1.put("worktime1","2022.6-2023.4");
        map1.put("company1","测试公司1");
        map1.put("post1","java开发");
        map1.put("workcontent1","软件开发");
        workList.add(map1);
        Map<String,Object> map2 = new HashMap<>();
        map2.put("worktime1","2023.5-2026.3");
        map2.put("company1","测试公司2");
        map2.put("post1","java开发");
        map2.put("workcontent1","软件开发");
        workList.add(map2);
        Map<String,Object> map3 = new HashMap<>();
        map3.put("worktime1","2026.6-至今");
        map3.put("company1","测试公司3");
        map3.put("post1","java开发");
        map3.put("workcontent1","软件开发");
        workList.add(map3);

        String outputPath = fillComplexTemplate(TEMPLATE_PATH, OUTPUT_PATH, baseInfo, workList, SIGNATURE_URL);
        System.out.println("PDF填充完成：" + outputPath);
    }

    /**
     * 方法1：根据PDF复杂模板（文本域、签名域、表格区域）填充数据并导出pdf文件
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

        PdfDocument pdf = new PdfDocument(new PdfReader(templatePath), new PdfWriter(outputPath));
        try {
            PdfAcroForm form = PdfAcroForm.getAcroForm(pdf, true);
            PdfPage page = pdf.getPage(1);
            // SimSun 支持中文，使用 Identity-H 编码并嵌入字体，避免中文乱码
            PdfFont font = PdfFontFactory.createFont(FONT_PATH, PdfEncodings.IDENTITY_H,
                    PdfFontFactory.EmbeddingStrategy.PREFER_EMBEDDED);

            // 1、填充普通文本域
            fillTextFields(form, baseInfo, font);

            // 2、填充签名域（签名域不能直接赋值图片，先移除域，再在原位置绘制签名图片）
            fillSignature(form, page, "LOGO", signatureUrl, pdf);

            // 3、填充表格区域（模板只有一行表格域，按行高向下复制出其余行）
            List<String> tableFieldList=Arrays.asList("worktime1", "company1", "post1", "workcontent1");
            fillTable(form, page, tableFieldList,workList, font, pdf);

            // 4、扁平化：把表单域转成普通页面内容，阅读器不再绘制“可编辑域”的浅色高亮背景
            //    如需保留可编辑，删除此行并改为 field.setReadOnly(true)
            form.flattenFields();
        } finally {
            pdf.close();
        }
        return outputPath;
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
     * 填充表格区域：第一行复用模板自带文本域，其余行动态创建文本域并补画表格线
     */
    private static void fillTable(PdfAcroForm form, PdfPage page, List<String> tableFieldList,List<Map<String, Object>> tableDataList,
                                  PdfFont font, PdfDocument pdf) {
        // 以模板第一行表格域的位置为基准，推导每一列的位置
        List<Rectangle> firstRowRects = new ArrayList<>();
        for (String firstRowFieldName : tableFieldList) {
            PdfFormField field = form.getField(firstRowFieldName);
            if (field == null || field.getWidgets().isEmpty()) {
                System.out.println("未找到表格文本域：" + firstRowFieldName);
                return;
            }
            firstRowRects.add(field.getWidgets().get(0).getRectangle().toRectangle());
        }

        for (int rowIndex = 0; rowIndex < tableDataList.size(); rowIndex++) {
            Map<String, Object> rowData = tableDataList.get(rowIndex);
            for (int col = 0; col < tableFieldList.size(); col++) {
                Rectangle firstRect = firstRowRects.get(col);
                // 每行按表格行高向下平移
                Rectangle cellRect = new Rectangle(firstRect.getLeft(),
                        firstRect.getBottom() - rowIndex * TABLE_ROW_HEIGHT,
                        firstRect.getWidth(), firstRect.getHeight());
                // 数据统一使用第一行字段名作为key，字段名末尾数字替换为当前行号（worktime1 -> worktime2）
                String firstRowFieldName = tableFieldList.get(col);
                String fieldName = firstRowFieldName.replaceAll("\\d+$", String.valueOf(rowIndex + 1));
                Object cellValue = rowData.get(firstRowFieldName);
                String value = cellValue == null ? "" : cellValue.toString();

                if (rowIndex == 0) {
                    // 第一行：模板自带的文本域直接赋值
                    form.getField(fieldName).setValue(value, font, FONT_SIZE);
                } else {
                    // 其余行：模板中没有对应域，动态创建文本域（worktime2、worktime3...）
                    PdfTextFormField newField = PdfFormField.createText(pdf, cellRect, fieldName,
                            value, font, FONT_SIZE);
                    form.addField(newField, page);
                }
            }
        }

        // 为新增的表格行补画表格线
        if (tableDataList.size() > 1) {
            drawExtraTableLines(page, pdf, tableDataList.size());
        }
    }

    /**
     * 为扩展出来的表格行绘制横线和竖线，与模板原有表格线衔接
     */
    private static void drawExtraTableLines(PdfPage page, PdfDocument pdf, int rowCount) {
        float lastRowBottom = TABLE_FIRST_BOTTOM - (rowCount - 1) * TABLE_ROW_HEIGHT;
        PdfCanvas canvas = new PdfCanvas(page.newContentStreamAfter(), page.getResources(), pdf);
        canvas.setLineWidth(0.96f);

        // 竖线：从第一行底部继续向下延伸到最后一行
        for (float x : TABLE_LINE_X) {
            canvas.moveTo(x, TABLE_FIRST_BOTTOM).lineTo(x, lastRowBottom).stroke();
        }
        // 横线：每新增一行画一条底线
        for (int i = 1; i < rowCount; i++) {
            float y = TABLE_FIRST_BOTTOM - i * TABLE_ROW_HEIGHT;
            canvas.moveTo(TABLE_LINE_X[0], y)
                    .lineTo(TABLE_LINE_X[TABLE_LINE_X.length - 1], y)
                    .stroke();
        }
    }

    /**
     * 读取签名图片：支持 http/https URL 和本地文件，读取失败返回 null
     */
    private static byte[] loadImageBytes(String urlOrPath) {
        try {
            if (urlOrPath.startsWith("http://") || urlOrPath.startsWith("https://")) {
                try (InputStream in = new URL(urlOrPath).openStream();
                     ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                    byte[] buffer = new byte[8192];
                    int len;
                    while ((len = in.read(buffer)) != -1) {
                        out.write(buffer, 0, len);
                    }
                    return out.toByteArray();
                }
            }
            return Files.readAllBytes(Paths.get(urlOrPath));
        } catch (IOException e) {
            System.out.println("签名图片加载失败：" + urlOrPath + "，原因：" + e.getMessage());
            return null;
        }
    }
}
