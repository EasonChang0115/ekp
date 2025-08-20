package com.example.ekp.utils;

import org.springframework.stereotype.Component;
import java.util.*;

@Component
public class SimpleChunker {
    public List<String> chunk(String text, int size, int overlap) {
        List<String> out = new ArrayList<>();
        if (text == null || text.isBlank()) return out;
        int n = text.length();
        for (int i = 0; i < n; i += Math.max(1, size - overlap)) {
            int end = Math.min(i + size, n);
            out.add(text.substring(i, end));
            if (end == n) break;
        }
        return out;
    }
}