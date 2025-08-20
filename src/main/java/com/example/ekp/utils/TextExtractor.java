package com.example.ekp.utils;


import org.apache.tika.Tika;
import org.apache.tika.metadata.Metadata;
import org.springframework.stereotype.Component;

import java.io.*;

@Component
public class TextExtractor {
    private final Tika tika = new Tika();

    public String extract(InputStream is) throws IOException {
        try (InputStream in = is) {
            return tika.parseToString(in, new Metadata());
        } catch (Exception e) {
            throw new IOException("Extract text failed: " + e.getMessage(), e);
        }
    }
}
