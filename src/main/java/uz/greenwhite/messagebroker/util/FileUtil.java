package uz.greenwhite.messagebroker.util;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.security.NoSuchAlgorithmException;

public class FileUtil {
    
    public static String read(String path) {
        try {
            return Files.readString(Paths.get(path), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new RuntimeException(ex.getMessage());
        }
    }

    public static byte[] readInputStream(InputStream inputStream) {
        try (ByteArrayOutputStream buf = new ByteArrayOutputStream()) {
            int len;
            byte[] data = new byte[16384];

            while ((len = inputStream.read(data, 0, data.length)) != -1) {
                buf.write(data, 0, len);
            }

            return buf.toByteArray();
        } catch (IOException e) {
            throw new RuntimeException("Failed to read input stream", e);
        }
    }

    public static String shaHex(byte[] bytes) {
        StringBuilder result = new StringBuilder();
        for (byte b : bytes) {
            result.append(String.format("%02x", b & 0xff));
        }
        return result.toString();
    }

    public static String calcSHA(byte[] data) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(data);
            return shaHex(md.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 algorithm not found", e);
        }
    }

    public static String calcSHA(InputStream is) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[102400]; // 100KB buffer
            int bytesRead;

            while ((bytesRead = is.read(buffer)) != -1) {
                md.update(buffer, 0, bytesRead);
            }

            return shaHex(md.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 algorithm not found", e);
        } catch (IOException e) {
            throw new RuntimeException("Failed to read input stream", e);
        }
    }
}