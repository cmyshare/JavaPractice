package com.open.csvcrud;

import okhttp3.*;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * @author CmyShare
 * @date 2026/4/26
 */
public class CsvTest {
    private static final OkHttpClient httpClient = new OkHttpClient();
    private static final String FILE_UPLOAD_URL = "http://your-file-server/api/upload";

    public static String processCsvByUrl(String sourceFileUrl) throws Exception {
        // 1. 创建临时文件（会自动根据系统放在 Windows 的 Temp 或 Linux 的 /tmp 目录下）
        Path sourceTempFile = Files.createTempFile("source_csv_", ".csv");
        Path resultTempFile = Files.createTempFile("result_csv_", ".csv");

        try {
            // 第一步：下载远程文件
            downloadFile(sourceFileUrl, sourceTempFile);

            // 第二步：第一遍扫描，获取最大列数
            int maxColumns = findMaxColumns(sourceTempFile);
            System.out.println("文件扫描完成，最大列数为: " + maxColumns);

            // 第三步：第二遍扫描，处理数据
            processAndWriteData(sourceTempFile, resultTempFile, maxColumns);

            // 第四步：跨平台兼容的本地保存逻辑
            String localFilePath = saveFileToLocal(resultTempFile);
            System.out.println("文件已保存至本地: " + localFilePath);

            // 第五步：上传并返回结果
            return uploadFileToServer(resultTempFile);

        } finally {
            // 无论成功失败，清理临时文件，防止磁盘占满
            Files.deleteIfExists(sourceTempFile);
            //Files.deleteIfExists(resultTempFile);
        }
    }

    private static void downloadFile(String url, Path savePath) throws IOException {
        Request request = new Request.Builder().url(url).build();
        try (Response response = httpClient.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new IOException("下载文件失败，状态码: " + response.code());
            }

            // 使用经典的缓冲流方式进行文件写入（兼容 Java 8 及以下版本）
            try (InputStream in = Objects.requireNonNull(response.body()).byteStream();
                 OutputStream out = Files.newOutputStream(savePath)) {

                byte[] buffer = new byte[8192]; // 8KB 缓冲区
                int bytesRead;
                while ((bytesRead = in.read(buffer)) != -1) {
                    out.write(buffer, 0, bytesRead);
                }
                out.flush();
            }
        }
    }
    private static int findMaxColumns(Path filePath) throws IOException {
        int maxCols = 0;
        // 显式指定 UTF-8 编码，防止跨平台乱码
        try (Reader reader = Files.newBufferedReader(filePath, StandardCharsets.UTF_8);
             CSVParser parser = new CSVParser(reader, CSVFormat.DEFAULT.withTrim())) {

            for (CSVRecord record : parser) {
                if (record.size() > maxCols) {
                    maxCols = record.size();
                }
            }
        }
        return maxCols;
    }

    private static void processAndWriteData(Path sourcePath, Path resultPath, int maxColumns) throws IOException {
        try (Reader reader = Files.newBufferedReader(sourcePath, StandardCharsets.UTF_8);
             CSVParser parser = new CSVParser(reader, CSVFormat.DEFAULT.withTrim());
             Writer writer = Files.newBufferedWriter(resultPath, StandardCharsets.UTF_8);
             CSVPrinter printer = new CSVPrinter(writer, CSVFormat.DEFAULT)) {

            for (CSVRecord record : parser) {
                List<String> rowList = new ArrayList<>();
                for (String value : record) {
                    rowList.add(value);
                }

                // 动态补全列
                while (rowList.size() < maxColumns) {
                    rowList.add("");
                }

                // 校验是否包含“中国”
                boolean hasChina = false;
                for (String cell : rowList) {
                    if (cell != null && cell.contains("中国")) {
                        hasChina = true;
                        break;
                    }
                }

                String result = hasChina ? "是" : "否";
                rowList.add(result);
                printer.printRecord(rowList);
            }
        }
    }

    /**
     * 跨平台兼容的本地文件保存方法
     */
    private static String saveFileToLocal(Path tempFile) throws IOException {
        String originalFileName = tempFile.getFileName().toString();
        String newFileName = originalFileName.replace(".csv", "") + "_result.csv";

        // 【核心改动】不再使用 D:/，而是获取当前操作系统的临时目录
        // Windows 下通常是 C:\Users\你的用户名\AppData\Local\Temp\csv_output
        // Linux 下通常是 /tmp/csv_output
        String systemTempDir = System.getProperty("java.io.tmpdir");
        Path localSaveDir = Paths.get(systemTempDir, "csv_output");

        // 如果目录不存在则自动创建（兼容 Windows 和 Linux 的目录创建规则）
        Files.createDirectories(localSaveDir);

        // 使用 resolve 自动拼接路径，彻底告别手动写斜杠的跨平台烦恼
        Path finalPath = localSaveDir.resolve(newFileName);
        Files.copy(tempFile, finalPath, StandardCopyOption.REPLACE_EXISTING);

        return finalPath.toString();
    }

    private static String uploadFileToServer(Path filePath) throws IOException {
        RequestBody fileBody = RequestBody.create(
                Files.readAllBytes(filePath),
                MediaType.parse("text/csv")
        );

        RequestBody requestBody = new MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("file", filePath.getFileName().toString(), fileBody)
                .build();

        Request request = new Request.Builder()
                .url(FILE_UPLOAD_URL)
                .post(requestBody)
                .build();

        try (Response response = httpClient.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new IOException("上传文件失败: " + response.message());
            }
            return Objects.requireNonNull(response.body()).string();
        }
    }

    public static void main(String[] args) {
        try {
            processCsvByUrl("https://static.cmyshare.cn/csv%E6%B5%8B%E8%AF%95%E6%95%B0%E6%8D%AE.csv");
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
