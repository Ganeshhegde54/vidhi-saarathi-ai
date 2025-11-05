package com.vidhi.saarathi.controller;

import com.vidhi.saarathi.dto.AnalyzeRequest;
import com.vidhi.saarathi.dto.AnalyzeResponse;
import com.vidhi.saarathi.service.AiService;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
public class ApiController {

    private final AiService aiService;

    public ApiController(AiService aiService) { this.aiService = aiService; }

    @GetMapping("/health")
    public Map<String, Object> health(){
        return Map.of("status","ok");
    }

    @GetMapping("/api/quota")
    public Map<String,Object> quota(){
        return aiService.quota();
    }

    @PostMapping(value="/api/analyze", consumes=MediaType.APPLICATION_JSON_VALUE, produces=MediaType.APPLICATION_JSON_VALUE)
    public AnalyzeResponse analyze(@Valid @RequestBody AnalyzeRequest req){
        return aiService.analyze(req.getPrompt());
    }
}
