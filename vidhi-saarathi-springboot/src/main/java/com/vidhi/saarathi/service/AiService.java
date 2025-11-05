package com.vidhi.saarathi.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vidhi.saarathi.dto.AnalyzeResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.TimeUnit;

@Service
public class AiService {

    private final WebClient webClient;
    private final ObjectMapper mapper = new ObjectMapper();

    private static class ModelCfg {
        String name;
        String endpoint;
        int timeoutMs;
        int priority;
        ModelCfg(String n, String e, int t, int p){ name=n; endpoint=e; timeoutMs=t; priority=p; }
    }
    private static class KeyStats {
        String name;
        String key;
        int priority;
        long usageCount=0;
        long successCount=0;
        long errorCount=0;
        long lastUsed=0;
        long lastSuccess=0;
        KeyStats(String n,String k,int p){ name=n; key=k; priority=p; }
        Map<String,Object> toMap(){
            Map<String,Object> m=new HashMap<>();
            m.put("name",name); m.put("priority",priority); m.put("usageCount",usageCount);
            m.put("successCount",successCount); m.put("errorCount",errorCount);
            m.put("lastUsed",lastUsed); m.put("lastSuccess",lastSuccess);
            return m;
        }
    }

    private final List<ModelCfg> models;
    private final List<KeyStats> keys;

    public AiService(WebClient webClient,
                     @Value("${GEMINI_API_KEY_1:}") String key1,
                     @Value("${GEMINI_API_KEY_2:}") String key2,
                     @Value("${GEMINI_API_KEY_3:}") String key3) {
        this.webClient = webClient;
        this.models = List.of(
                new ModelCfg("gemini-2.5-pro","https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-pro:generateContent",180000,1),
                new ModelCfg("gemini-1.5-pro","https://generativelanguage.googleapis.com/v1beta/models/gemini-1.5-pro:generateContent",120000,2),
                new ModelCfg("gemini-1.5-flash","https://generativelanguage.googleapis.com/v1beta/models/gemini-1.5-flash:generateContent",90000,3)
        );
        List<KeyStats> ks = new ArrayList<>();
        if(!key1.isBlank()) ks.add(new KeyStats("Primary Key", key1, 1));
        if(!key2.isBlank()) ks.add(new KeyStats("Secondary Key", key2, 2));
        if(!key3.isBlank()) ks.add(new KeyStats("Backup Key", key3, 3));
        this.keys = ks;
    }

    public Map<String,Object> quota(){
        Map<String,Object> out = new LinkedHashMap<>();
        out.put("keys", keys.stream().map(KeyStats::toMap).toList());
        return out;
    }

    public AnalyzeResponse analyze(String prompt){
        AnalyzeResponse res = new AnalyzeResponse();
        Exception lastEx = null;
        int totalAttempts = 0;
        int maxRetries = 2;
        long baseDelayMs = 2000;

        for(ModelCfg model : models){
            for(KeyStats key : keys){
                for(int retry=0; retry<=maxRetries; retry++){
                    totalAttempts++;
                    key.usageCount++; key.lastUsed=System.currentTimeMillis();
                    try{
                        long start = System.nanoTime();

                        // Build request JSON
                        Map<String,Object> body = Map.of(
                                "contents", List.of(
                                        Map.of("parts", List.of(Map.of("text", prompt)))
                                )
                        );

                        ClientResponse resp = webClient.post()
                                .uri(model.endpoint + "?key=" + key.key)
                                .bodyValue(body)
                                .exchangeToMono(Mono::just)
                                .block(Duration.ofMillis(model.timeoutMs));

                        if(resp == null){
                            throw new RuntimeException("No response (null) from AI service");
                        }
                        if(resp.statusCode().is2xxSuccessful()){
                            String json = resp.bodyToMono(String.class).block();
                            JsonNode node = mapper.readTree(json);
                            String analysis = null;
                            try{
                                analysis = node.path("candidates").path(0).path("content").path("parts").path(0).path("text").asText();
                            }catch(Exception ignored){}
                            if(analysis != null && analysis.length() > 50){
                                key.successCount++; key.lastSuccess = System.currentTimeMillis();
                                long durMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
                                res.success = true;
                                res.analysis = analysis;
                                res.model = model.name;
                                res.keyUsed = key.name;
                                res.totalAttempts = totalAttempts;
                                res.requestTime = durMs;
                                res.retryCount = retry;
                                res.timestamp = Instant.now().toString();
                                return res;
                            } else {
                                throw new RuntimeException("Empty or invalid response from AI model");
                            }
                        } else {
                            String errBody = resp.bodyToMono(String.class).blockOptional().orElse("");
                            key.errorCount++;
                            int code = resp.rawStatusCode();
                            if(code == 429 || code == 503){
                                if(retry < maxRetries){
                                    long delay = (long)(baseDelayMs * Math.pow(2, retry));
                                    try { Thread.sleep(delay); } catch(InterruptedException ignored){}
                                    continue;
                                }
                            }
                            throw new RuntimeException("HTTP " + code + " " + errBody);
                        }
                    }catch(Exception ex){
                        key.errorCount++;
                        lastEx = ex;
                        // retry only for timeouts/network-ish
                        String msg = ex.getMessage()==null? "" : ex.getMessage().toLowerCase();
                        boolean retryable = msg.contains("timeout") || msg.contains("connection") || msg.contains("read timed out");
                        if(retry < maxRetries && retryable){
                            long delay = (long)(baseDelayMs * Math.pow(2, retry));
                            try { Thread.sleep(delay); } catch(InterruptedException ignored){}
                            continue;
                        }
                        break;
                    }
                }
            }
        }
        res.success = false;
        res.error = (lastEx!=null? lastEx.getMessage() : "No AI keys configured or all attempts failed");
        res.timestamp = Instant.now().toString();
        return res;
    }
}
