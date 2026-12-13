package com.ruoyi.service;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import javax.imageio.ImageIO;
import com.ruoyi.common.exception.ServiceException;
import com.sun.net.httpserver.HttpServer;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.springframework.mock.web.MockMultipartFile;
import static org.junit.Assert.*;

/** Exercise the actual HTTP and multipart contract using a generated image on loopback. */
public class FaceServiceClientTest
{
    private HttpServer server;
    private FaceServiceClient client;
    private MockMultipartFile image;
    private final AtomicReference<String> result = new AtomicReference<>("{\"faces\":[]}");
    private final AtomicReference<String> received = new AtomicReference<>();
    private final AtomicReference<String> requestPath = new AtomicReference<>();
    private final AtomicInteger calls = new AtomicInteger();

    @Before
    public void setUp() throws IOException
    {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            try (exchange)
            {
                calls.incrementAndGet();
                requestPath.set(exchange.getRequestURI().getPath());
                received.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.ISO_8859_1));
                byte[] body = result.get().getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
            }
        });
        server.start();
        client = new FaceServiceClient("http://127.0.0.1:" + server.getAddress().getPort());
        ByteArrayOutputStream jpeg = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), "jpeg", jpeg);
        image = new MockMultipartFile("file", "untrusted-name.jpg", "image/jpeg", jpeg.toByteArray());
    }

    @After
    public void tearDown()
    {
        server.stop(0);
    }

    @Test
    public void preservesOnlyTheRecognitionContract()
    {
        result.set("{\"faces\":[{\"matched\":true,\"name\":\"test-user\",\"distance\":4.5,\"bbox\":[0,1,2,3],\"unused\":\"ignored\"}]}");
        assertEquals(List.of(new FaceServiceClient.Face(true, "test-user", 4.5, List.of(0, 1, 2, 3))),
                client.recognize(image));
        assertEquals("/api/v1/face/recognize", requestPath.get());
        assertTrue(received.get().contains("name=\"file\"; filename=\"frame.jpg\""));
        assertFalse(received.get().contains("untrusted-name"));
    }

    @Test
    public void unmatchedOrUnknownLabelsDoNotIdentifyAnAccount()
    {
        result.set("{\"faces\":[{\"matched\":false,\"name\":\"test-user\"},{\"matched\":true,\"name\":\"Unknown\"}]}");
        for (FaceServiceClient.Face face : client.recognize(image))
        {
            assertFalse(face.matched());
            assertNull(face.name());
        }
    }

    @Test
    public void malformedOrOversizedRepliesFailClosed()
    {
        for (String bad : List.of("not JSON", "{}", "{\"faces\":[{\"matched\":\"false\"}]}",
                "{\"faces\":[],\"extra\":\"" + "x".repeat(70_000) + "\"}"))
        {
            result.set(bad);
            assertThrows(ServiceException.class, () -> client.recognize(image));
        }
    }

    @Test
    public void enrollmentUsesTheAccountAndReturnsOnlyASampleCount()
    {
        result.set("{\"saved\":[\"ignored-upstream-path\"]}");
        assertEquals(1, client.enroll("test-user", image));
        assertEquals("/api/v1/face/enroll", requestPath.get());
        assertTrue(received.get().contains("name=\"person_id\"\r\n\r\ntest-user\r\n"));
        result.set("{\"saved\":[]}");
        assertThrows(ServiceException.class, () -> client.enroll("test-user", image));
    }

    @Test
    public void invalidInputAndMissingConfigurationNeverSendAnImage()
    {
        assertThrows(ServiceException.class, () -> new FaceServiceClient("").recognize(image));
        assertThrows(ServiceException.class, () -> client.enroll("../invalid", image));
        assertThrows(ServiceException.class, () -> client.recognize(
                new MockMultipartFile("file", "frame.jpg", "image/jpeg", new byte[] {1, 2, 3})));
        assertThrows(ServiceException.class, () -> client.recognize(
                new MockMultipartFile("file", "frame.jpg", "image/jpeg", new byte[4 * 1024 * 1024 + 1])));
        assertEquals(0, calls.get());
    }
}
