package com.spring.memory.util;

public class FetchCloudinaryPublicId {
    public static String extractPublicId(String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        String[] parts = url.split("memory/", 2);
        if (parts.length < 2 || parts[1].isBlank()) {
            return null;
        }
        String nameWithExt = parts[1];                // hzcpj3ca937vhvlgyjvf.png
        return "memory/" + nameWithExt.replaceFirst("\\.[^.]+$", "");
    }
}
