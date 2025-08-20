package com.example.ekp.controller;

import com.example.ekp.service.RagService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/rag")
public class FileRagController {

    private final RagService rag;

    public FileRagController(RagService rag) {
        this.rag = rag;
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public UploadResp upload(@RequestPart("file") MultipartFile file) throws Exception {
        String fileId = rag.ingest(file);
        return new UploadResp(fileId, "uploaded");
    }

    @PostMapping(value = "/ask", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public AskResp ask(@RequestBody AskReq req) {
        int k = (req.k() != null && req.k() > 0) ? req.k() : 5;
        return new AskResp(rag.ask(req.question(), k));
    }

    public record UploadResp(String fileId, String status) {}
    public record AskReq(String question, Integer k) {}
    public record AskResp(String answer) {}
}