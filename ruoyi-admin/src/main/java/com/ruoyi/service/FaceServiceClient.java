package com.ruoyi.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ruoyi.common.exception.ServiceException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/** Adapter for the operator-configured face service. Image bytes are never persisted here. */
@Service
public class FaceServiceClient
{
    private static final int MAX_IMAGE_BYTES = 4 * 1024 * 1024;
    private static final int MAX_RESPONSE_BYTES = 64 * 1024;
    private static final ObjectMapper JSON = new ObjectMapper();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3))
            .followRedirects(HttpClient.Redirect.NEVER).build();
    private final URI origin;

    public FaceServiceClient(@Value("${ruoyi.face-service-url:}") String baseUrl)
    {
        origin = baseUrl.isBlank() ? null : URI.create(baseUrl.trim());
        if (origin != null && (!("https".equalsIgnoreCase(origin.getScheme()) || "http".equalsIgnoreCase(origin.getScheme()))
                || origin.getHost() == null || origin.getRawUserInfo() != null || origin.getRawQuery() != null
                || origin.getRawFragment() != null || !(origin.getPath().isEmpty() || "/".equals(origin.getPath()))))
        {
            throw new IllegalArgumentException("ruoyi.face-service-url 必须是 HTTP(S) 服务地址");
        }
    }

    public record Face(boolean matched, String name, Double distance, List<Integer> bbox) {}

    public static boolean validPersonId(String value)
    {
        return value != null && !value.isBlank() && value.length() <= 30 && value.equals(value.strip())
                && !value.equals(".") && !value.equals("..") && value.chars().noneMatch(c ->
                    Character.isISOControl(c) || c == '/' || c == '\\' || c == ':');
    }

    public List<Face> recognize(MultipartFile image)
    {
        JsonNode faces = post("/api/v1/face/recognize", image, null).path("faces");
        if (!faces.isArray() || faces.size() > 100)
        {
            throw invalidResponse();
        }
        List<Face> result = new ArrayList<>();
        for (JsonNode face : faces)
        {
            if (!face.isObject() || !face.path("matched").isBoolean())
            {
                throw invalidResponse();
            }
            String name = face.path("name").textValue();
            boolean matched = face.path("matched").booleanValue() && validPersonId(name)
                    && !"unknown".equalsIgnoreCase(name);
            JsonNode distance = face.path("distance");
            List<Integer> box = new ArrayList<>();
            JsonNode bounds = face.path("bbox");
            if (bounds.isArray() && bounds.size() == 4)
            {
                for (JsonNode value : bounds)
                {
                    if (!value.isIntegralNumber() || !value.canConvertToInt())
                    {
                        box.clear();
                        break;
                    }
                    box.add(value.intValue());
                }
            }
            result.add(new Face(matched, matched ? name : null,
                    distance.isNumber() && Double.isFinite(distance.doubleValue()) ? distance.doubleValue() : null, box));
        }
        return result;
    }

    public int enroll(String personId, MultipartFile image)
    {
        if (!validPersonId(personId))
        {
            throw new ServiceException("请填写有效的若依登录账号");
        }
        JsonNode saved = post("/api/v1/face/enroll", image, personId).path("saved");
        if (!saved.isArray() || saved.isEmpty())
        {
            throw new ServiceException("人脸样本未保存，请确保画面中只有一张清晰的正脸");
        }
        return saved.size();
    }

    private JsonNode post(String path, MultipartFile image, String personId)
    {
        if (origin == null)
        {
            throw new ServiceException("尚未配置人脸服务，请联系管理员");
        }
        byte[] jpeg = readJpeg(image);
        String boundary = "RuoYi-" + UUID.randomUUID();
        String fields = personId == null ? "" : "--" + boundary
                + "\r\nContent-Disposition: form-data; name=\"person_id\"\r\n\r\n" + personId + "\r\n";
        String header = fields + "--" + boundary
                + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"frame.jpg\"\r\nContent-Type: image/jpeg\r\n\r\n";
        HttpRequest request = HttpRequest.newBuilder(origin.resolve(path)).timeout(Duration.ofSeconds(12))
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(BodyPublishers.concat(BodyPublishers.ofString(header, StandardCharsets.UTF_8),
                        BodyPublishers.ofByteArray(jpeg), BodyPublishers.ofString("\r\n--" + boundary + "--\r\n"))).build();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        var future = http.sendAsync(request, HttpResponse.BodyHandlers.ofByteArrayConsumer(chunk ->
                chunk.ifPresent(data -> {
                    if (data.length > MAX_RESPONSE_BYTES - bytes.size())
                    {
                        throw invalidResponse();
                    }
                    bytes.writeBytes(data);
                })));
        try
        {
            int status = future.get(13, TimeUnit.SECONDS).statusCode();
            if (status < 200 || status >= 300)
            {
                throw new ServiceException("人脸服务未接受本次请求");
            }
            JsonNode result = JSON.readTree(bytes.toByteArray());
            if (result == null || !result.isObject())
            {
                throw invalidResponse();
            }
            return result;
        }
        catch (InterruptedException e)
        {
            Thread.currentThread().interrupt();
            throw new ServiceException("人脸服务请求已中断");
        }
        catch (TimeoutException | ExecutionException e)
        {
            throw new ServiceException("人脸服务暂时不可用，请稍后再试");
        }
        catch (IOException e)
        {
            throw invalidResponse();
        }
        finally
        {
            future.cancel(true);
        }
    }

    private static byte[] readJpeg(MultipartFile file)
    {
        if (file == null || file.isEmpty() || file.getSize() > MAX_IMAGE_BYTES
                || !"image/jpeg".equalsIgnoreCase(file.getContentType()))
        {
            throw new ServiceException("请提交 4 MiB 以内的 JPEG 照片");
        }
        try (InputStream input = file.getInputStream())
        {
            byte[] bytes = input.readNBytes(MAX_IMAGE_BYTES + 1);
            if (bytes.length < 5 || bytes.length > MAX_IMAGE_BYTES || bytes[0] != (byte) 0xff
                    || bytes[1] != (byte) 0xd8 || bytes[2] != (byte) 0xff
                    || bytes[bytes.length - 2] != (byte) 0xff || bytes[bytes.length - 1] != (byte) 0xd9)
            {
                throw new ServiceException("照片格式无效，请重新采集 JPEG 照片");
            }
            return bytes;
        }
        catch (IOException e)
        {
            throw new ServiceException("无法读取照片，请重新采集");
        }
    }

    private static ServiceException invalidResponse()
    {
        return new ServiceException("人脸服务返回的数据格式异常");
    }
}
