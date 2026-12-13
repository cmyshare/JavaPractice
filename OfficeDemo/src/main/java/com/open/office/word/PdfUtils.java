package com.open.office.word;

import com.itextpdf.forms.PdfAcroForm;
import com.itextpdf.forms.fields.PdfFormField;
import com.itextpdf.forms.fields.PdfTextFormField;
import com.itextpdf.io.font.PdfEncodings;
import com.itextpdf.io.image.ImageData;
import com.itextpdf.io.image.ImageDataFactory;
import com.itextpdf.kernel.font.PdfFont;
import com.itextpdf.kernel.font.PdfFontFactory;
import com.itextpdf.kernel.geom.IShape;
import com.itextpdf.kernel.geom.Point;
import com.itextpdf.kernel.geom.Rectangle;
import com.itextpdf.kernel.geom.Subpath;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfPage;
import com.itextpdf.kernel.pdf.PdfReader;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.kernel.pdf.canvas.PdfCanvas;
import com.itextpdf.kernel.pdf.canvas.parser.EventType;
import com.itextpdf.kernel.pdf.canvas.parser.PdfCanvasProcessor;
import com.itextpdf.kernel.pdf.canvas.parser.data.IEventData;
import com.itextpdf.kernel.pdf.canvas.parser.data.PathRenderInfo;
import com.itextpdf.kernel.pdf.canvas.parser.listener.IEventListener;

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
    /** 表格列对应的数据key，顺序与模板表格列从左到右一致 */
    private static final List<String> TABLE_FIELD_LIST = Arrays.asList("worktime1", "company1", "post1", "workcontent1");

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

            // 样式全部从模板文件实时读取：字号取文本域默认外观，行高、表格线位置和线宽取模板页面里的表格线
            TemplateStyle style = readTemplateStyle(form, pdf, TABLE_FIELD_LIST);

            // 1、填充普通文本域
            fillTextFields(form, baseInfo, font, style.fontSize);

            // 2、填充签名域（签名域不能直接赋值图片，先移除域，再在原位置绘制签名图片）
            fillSignature(form, page, "LOGO", signatureUrl, pdf);

            // 3、填充表格区域（模板只有一行表格域，按模板行高向下复制出其余行）
            fillTable(form, page, TABLE_FIELD_LIST, workList, font, pdf, style);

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
    private static void fillTextFields(PdfAcroForm form, Map<String, String> data, PdfFont font, float fontSize) {
        for (Map.Entry<String, String> entry : data.entrySet()) {
            PdfFormField field = form.getField(entry.getKey());
            if (field == null) {
                System.out.println("未找到文本域：" + entry.getKey());
                continue;
            }
            // 指定中文字体和字号（字号取自模板域），iText会同步生成域的外观流
            field.setValue(entry.getValue(), font, fontSize);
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
    private static void fillTable(PdfAcroForm form, PdfPage page, List<String> tableFieldList,
                                  List<Map<String, Object>> tableDataList, PdfFont font, PdfDocument pdf,
                                  TemplateStyle style) {
        // 单元格位置取自模板第一行表格域，行高、竖线、线宽等样式同样来自模板
        List<Rectangle> firstRowRects = style.cellRects;
        if (firstRowRects.size() != tableFieldList.size()) {
            return;
        }

        for (int rowIndex = 0; rowIndex < tableDataList.size(); rowIndex++) {
            Map<String, Object> rowData = tableDataList.get(rowIndex);
            for (int col = 0; col < tableFieldList.size(); col++) {
                Rectangle firstRect = firstRowRects.get(col);
                // 每行按模板表格的行高向下平移
                Rectangle cellRect = new Rectangle(firstRect.getLeft(),
                        firstRect.getBottom() - rowIndex * style.rowHeight,
                        firstRect.getWidth(), firstRect.getHeight());
                // 数据统一使用第一行字段名作为key，字段名末尾数字替换为当前行号（worktime1 -> worktime2）
                String firstRowFieldName = tableFieldList.get(col);
                String fieldName = firstRowFieldName.replaceAll("\\d+$", String.valueOf(rowIndex + 1));
                Object cellValue = rowData.get(firstRowFieldName);
                String value = cellValue == null ? "" : cellValue.toString();

                if (rowIndex == 0) {
                    // 第一行：模板自带的文本域直接赋值
                    form.getField(fieldName).setValue(value, font, style.fontSize);
                } else {
                    // 其余行：模板中没有对应域，动态创建文本域（worktime2、worktime3...）
                    PdfTextFormField newField = PdfFormField.createText(pdf, cellRect, fieldName,
                            value, font, style.fontSize);
                    form.addField(newField, page);
                }
            }
        }

        // 为新增的表格行补画表格线
        if (tableDataList.size() > 1) {
            drawExtraTableLines(page, pdf, tableDataList.size(), style);
        }
    }

    /**
     * 为扩展出来的表格行绘制横线和竖线，与模板原有表格线衔接
     */
    private static void drawExtraTableLines(PdfPage page, PdfDocument pdf, int rowCount, TemplateStyle style) {
        float lastRowBottom = style.firstRowBottom - (rowCount - 1) * style.rowHeight;
        PdfCanvas canvas = new PdfCanvas(page.newContentStreamAfter(), page.getResources(), pdf);
        canvas.setLineWidth(style.lineWidth);

        // 竖线：从第一行底部继续向下延伸到最后一行
        for (float x : style.lineXs) {
            canvas.moveTo(x, style.firstRowBottom).lineTo(x, lastRowBottom).stroke();
        }
        // 横线：每新增一行画一条底线
        for (int i = 1; i < rowCount; i++) {
            float y = style.firstRowBottom - i * style.rowHeight;
            canvas.moveTo(style.lineXs[0], y)
                    .lineTo(style.lineXs[style.lineXs.length - 1], y)
                    .stroke();
        }
    }

    /**
     * 模板样式：字号、表格行高、表格底部Y坐标、竖线X坐标、线宽全部从模板文件实时读取，
     * 调用方只需要组装要填充的数据，不需要再维护模板的排版参数。
     */
    private static class TemplateStyle {
        /** 表单字体大小（pt），取自模板文本域的默认外观 */
        private float fontSize = 10f;
        /** 表格行高（pt），取自模板表格横线间距 */
        private float rowHeight;
        /** 表格第一行底部Y坐标（pt），取自模板表格最下方的一条横线 */
        private float firstRowBottom;
        /** 表格竖向分隔线X坐标（pt），取自模板表格竖线 */
        private float[] lineXs = new float[0];
        /** 表格线宽（pt），取自模板表格线的实际可见宽度 */
        private float lineWidth = 1f;
        /** 表格第一行各单元格的位置（pt），取自模板表格文本域 */
        private final List<Rectangle> cellRects = new ArrayList<>();
    }

    /**
     * 从模板文件实时读取样式：
     * 字号取文本域的默认外观；表格的行高、首行底部Y、竖线X、线宽取模板页面内容流里画出的表格线
     *
     * @param form           模板表单
     * @param pdf            模板文档
     * @param tableFieldList 表格首行字段名，用于定位单元格
     * @return 模板样式
     */
    private static TemplateStyle readTemplateStyle(PdfAcroForm form, PdfDocument pdf,
                                                  List<String> tableFieldList) {
        TemplateStyle style = new TemplateStyle();

        // 1、表格首行单元格位置：新增行以此为基准按模板行高向下平移
        for (String fieldName : tableFieldList) {
            PdfFormField field = form.getField(fieldName);
            if (field == null || field.getWidgets().isEmpty()) {
                System.out.println("未找到表格文本域：" + fieldName);
                style.cellRects.clear();
                break;
            }
            style.cellRects.add(field.getWidgets().get(0).getRectangle().toRectangle());
        }

        // 2、字号：优先取表格首行域，取不到再退化到表单里任意文本域
        style.fontSize = readFontSize(form, tableFieldList);

        // 3、表格线：解析模板页内容流，识别横线、竖线和线宽
        LineCollector collector = new LineCollector();
        new PdfCanvasProcessor(collector).processPageContent(pdf.getPage(1));
        readTableGeometry(style, collector);

        return style;
    }

    /**
     * 读取模板文本域的字号：自动字号（0）的域会被跳过
     */
    private static float readFontSize(PdfAcroForm form, List<String> tableFieldList) {
        for (String fieldName : tableFieldList) {
            PdfFormField field = form.getField(fieldName);
            if (field != null && field.getFontSize() > 0) {
                return field.getFontSize();
            }
        }
        for (PdfFormField field : form.getFormFields().values()) {
            if (field instanceof PdfTextFormField && field.getFontSize() > 0) {
                return field.getFontSize();
            }
        }
        return 10f;
    }

    /**
     * 从模板页面画出的线条里还原表格几何：横线间距即行高，最下方横线即第一行底部，竖线即列分隔线
     */
    private static void readTableGeometry(TemplateStyle style, LineCollector collector) {
        // 表格宽度用首行单元格的左右边界估算，用来从页面所有横线里挑出属于表格的那几条
        float tableLeft = Float.MAX_VALUE;
        float tableRight = -Float.MAX_VALUE;
        float cellHeight = 0f;
        for (Rectangle rect : style.cellRects) {
            tableLeft = Math.min(tableLeft, rect.getLeft());
            tableRight = Math.max(tableRight, rect.getRight());
            cellHeight = Math.max(cellHeight, rect.getHeight());
        }
        boolean hasCells = !style.cellRects.isEmpty();

        // 1、表格横线：长度与表格宽度一致；最下方一条是第一行底部，最近的上邻横线间距是行高
        List<Float> tableLineYs = new ArrayList<>();
        for (float[] line : collector.horizontalLines) {
            float length = line[2] - line[1];
            if (!hasCells || Math.abs(length - (tableRight - tableLeft)) <= 3f) {
                addUnique(tableLineYs, line[0]);
            }
        }
        Collections.sort(tableLineYs);
        if (tableLineYs.size() >= 2) {
            style.firstRowBottom = tableLineYs.get(0);
            style.rowHeight = tableLineYs.get(1) - tableLineYs.get(0);
        }

        // 2、表格竖线：X落在表格宽度内，且穿过第一行数据区域
        List<Float> lineXs = new ArrayList<>();
        for (float[] line : collector.verticalLines) {
            float x = line[0];
            if (hasCells && (x < tableLeft - 5f || x > tableRight + 5f)) {
                continue;
            }
            if (style.rowHeight > 0 && (line[2] < style.firstRowBottom + style.rowHeight - 0.5f
                    || line[1] > style.firstRowBottom + 0.5f)) {
                continue;
            }
            addUnique(lineXs, x);
        }
        Collections.sort(lineXs);
        if (lineXs.size() >= 2) {
            style.lineXs = toArray(lineXs);
        } else if (hasCells) {
            // 模板表格线识别失败时，用首行单元格的左右边界兜底
            List<Float> fallbackXs = new ArrayList<>();
            for (Rectangle rect : style.cellRects) {
                addUnique(fallbackXs, rect.getLeft());
            }
            addUnique(fallbackXs, style.cellRects.get(style.cellRects.size() - 1).getRight());
            Collections.sort(fallbackXs);
            style.lineXs = toArray(fallbackXs);
        }

        // 3、线宽：模板表格线多以细长填充矩形绘制，取它的短边；否则退回描边线宽
        style.lineWidth = collector.getVisibleLineWidth();

        // 4、兜底：横线识别失败时，用首行单元格的底部和高度推算
        if (style.rowHeight <= 0 && hasCells) {
            style.firstRowBottom = style.cellRects.get(0).getBottom();
            style.rowHeight = cellHeight;
        }
    }

    /**
     * 把坐标列表转为数组
     */
    private static float[] toArray(List<Float> values) {
        float[] array = new float[values.size()];
        for (int i = 0; i < values.size(); i++) {
            array[i] = values.get(i);
        }
        return array;
    }

    /**
     * 加入坐标并去重：同一条表格线可能同时由描边和填充矩形画出，间距小于0.8pt视为同一条
     */
    private static void addUnique(List<Float> values, float value) {
        for (float exists : values) {
            if (Math.abs(exists - value) < 0.8f) {
                return;
            }
        }
        values.add(value);
    }

    /**
     * 页面路径收集器：把模板页面里画出的线条还原成横线、竖线和线宽
     */
    private static class LineCollector implements IEventListener {

        /** 横线：{y, xStart, xEnd} */
        private final List<float[]> horizontalLines = new ArrayList<>();
        /** 竖线：{x, yStart, yEnd} */
        private final List<float[]> verticalLines = new ArrayList<>();
        /** 细长填充矩形的短边宽度之和，用于还原模板表格线的可见线宽 */
        private float fillLineWidthSum;
        /** 细长填充矩形的个数 */
        private int fillLineCount;
        /** 描边线宽 */
        private float strokeLineWidth;
        /** 有效线条的最小长度（pt），用于过滤文字笔画、装饰点等短路径 */
        private static final float MIN_LINE_LENGTH = 10f;

        @Override
        public void eventOccurred(IEventData data, EventType type) {
            if (type != EventType.RENDER_PATH) {
                return;
            }
            PathRenderInfo info = (PathRenderInfo) data;
            int operation = info.getOperation();
            if (operation != PathRenderInfo.STROKE && operation != PathRenderInfo.FILL) {
                return;
            }
            for (Subpath subpath : info.getPath().getSubpaths()) {
                float[] bounds = getBounds(subpath);
                if (bounds == null) {
                    continue;
                }
                float width = bounds[2] - bounds[0];
                float height = bounds[3] - bounds[1];
                if (operation == PathRenderInfo.STROKE) {
                    // 描边线条：细长的单段路径即表格线
                    if (height >= MIN_LINE_LENGTH && width <= 0.5f) {
                        verticalLines.add(new float[]{bounds[0], bounds[1], bounds[3]});
                        strokeLineWidth = Math.max(strokeLineWidth, info.getLineWidth());
                    } else if (width >= MIN_LINE_LENGTH && height <= 0.5f) {
                        horizontalLines.add(new float[]{bounds[1], bounds[0], bounds[2]});
                        strokeLineWidth = Math.max(strokeLineWidth, info.getLineWidth());
                    }
                } else {
                    // 填充线条：模板表格线常画成细长矩形，短边就是这条线的可见宽度
                    if (height >= MIN_LINE_LENGTH && width > 0 && width < 2f) {
                        verticalLines.add(new float[]{bounds[0] + width / 2f, bounds[1], bounds[3]});
                        fillLineWidthSum += width;
                        fillLineCount++;
                    } else if (width >= MIN_LINE_LENGTH && height > 0 && height < 2f) {
                        horizontalLines.add(new float[]{bounds[1] + height / 2f, bounds[0], bounds[2]});
                        fillLineWidthSum += height;
                        fillLineCount++;
                    }
                }
            }
        }

        @Override
        public Set<EventType> getSupportedEvents() {
            return null;
        }

        /**
         * 表格线的可见线宽：优先用填充矩形的短边，其次用描边线宽
         */
        private float getVisibleLineWidth() {
            if (fillLineCount > 0) {
                return fillLineWidthSum / fillLineCount;
            }
            return strokeLineWidth > 0 ? strokeLineWidth : 1f;
        }

        /**
         * 计算子路径的外接矩形，返回 {minX, minY, maxX, maxY}
         */
        private static float[] getBounds(Subpath subpath) {
            float minX = Float.MAX_VALUE;
            float minY = Float.MAX_VALUE;
            float maxX = -Float.MAX_VALUE;
            float maxY = -Float.MAX_VALUE;
            for (IShape segment : subpath.getSegments()) {
                for (Point point : segment.getBasePoints()) {
                    minX = Math.min(minX, (float) point.getX());
                    minY = Math.min(minY, (float) point.getY());
                    maxX = Math.max(maxX, (float) point.getX());
                    maxY = Math.max(maxY, (float) point.getY());
                }
            }
            if (minX == Float.MAX_VALUE) {
                return null;
            }
            return new float[]{minX, minY, maxX, maxY};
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
