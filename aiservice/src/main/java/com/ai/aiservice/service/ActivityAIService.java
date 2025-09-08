package com.ai.aiservice.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.springframework.stereotype.Service;

import com.ai.aiservice.model.Activity;
import com.ai.aiservice.model.Recommendation;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
@RequiredArgsConstructor
public class ActivityAIService {
    private final GeminiService geminiService;

    public Recommendation generateRecommendation(Activity activity) {
        String prompt = createPromptForActivity(activity);
        String aiResponse = geminiService.getAnswer(prompt);
        log.info("RAW RESPONSE FROM AI: {}", aiResponse);
        return processAiResponse(activity, aiResponse);
    }
    
    private String cleanJsonResponse(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            log.warn("Empty or null response received");
            return "";
        }

        String cleaned = raw.trim();
        
        // Remove code blocks with various formats
        cleaned = cleaned.replaceAll("```json\\s*", "");
        cleaned = cleaned.replaceAll("```\\s*", "");
        cleaned = cleaned.replaceAll("`", "");
        
        // Remove common prefixes that AI might add
        cleaned = cleaned.replaceAll("(?i)^.*?here's the analysis:?\\s*", "");
        cleaned = cleaned.replaceAll("(?i)^.*?here's the json:?\\s*", "");
        cleaned = cleaned.replaceAll("(?i)^.*?response:?\\s*", "");
        
        // Find JSON object boundaries
        int start = cleaned.indexOf('{');
        int end = cleaned.lastIndexOf('}');
        
        if (start != -1 && end != -1 && end > start) {
            cleaned = cleaned.substring(start, end + 1);
        }
        
        // Remove any trailing text after the JSON
        cleaned = cleaned.trim();
        
        log.info("CLEANED JSON: {}", cleaned);
        return cleaned;
    }

    private Recommendation processAiResponse(Activity activity, String aiResponse) {
        try {
            String cleaned = cleanJsonResponse(aiResponse);
            
            // Validate basic JSON structure
            if (cleaned.isEmpty() || !cleaned.startsWith("{") || !cleaned.endsWith("}")) {
                log.error("Invalid JSON structure after cleaning. Cleaned response: {}", cleaned);
                return createDefaultRecommendation(activity, "Invalid JSON structure");
            }
            
            ObjectMapper mapper = new ObjectMapper();
            JsonNode analysisJson;
            
            try {
                analysisJson = mapper.readTree(cleaned);
            } catch (Exception jsonException) {
                log.error("JSON parsing failed. Cleaned response: {}", cleaned, jsonException);
                return createDefaultRecommendation(activity, "JSON parsing error: " + jsonException.getMessage());
            }
            
            // Validate required JSON structure
            if (!analysisJson.has("analysis")) {
                log.error("Missing 'analysis' node in response: {}", cleaned);
                return createDefaultRecommendation(activity, "Missing analysis node");
            }
            
            JsonNode analysisNode = analysisJson.path("analysis");
            
            StringBuilder fullAnalysis = new StringBuilder();
            addAnalysisSection(fullAnalysis, analysisNode, "overall", "Overall: ");
            addAnalysisSection(fullAnalysis, analysisNode, "pace", "Pace: ");
            addAnalysisSection(fullAnalysis, analysisNode, "heartRate", "Heart Rate: ");
            addAnalysisSection(fullAnalysis, analysisNode, "caloriesBurned", "Calories: ");

            List<String> improvements = extractImprovements(analysisJson.path("improvements"));
            List<String> suggestions = extractSuggestions(analysisJson.path("suggestions"));
            List<String> safety = extractSafetyGuidelines(analysisJson.path("safety"));

            Recommendation recommendation = Recommendation.builder()
                    .activityId(activity.getId())
                    .userId(activity.getUserId())
                    .activityType(activity.getType())
                    .recommendation(fullAnalysis.toString().trim())
                    .improvements(improvements)
                    .suggestions(suggestions)
                    .safety(safety)
                    .createdAt(LocalDateTime.now())
                    .build();
                    
            log.info("Successfully created recommendation for activity: {}", activity.getId());
            return recommendation;

        } catch (Exception e) {
            log.error("Unexpected error processing AI response for activity: {}. Raw response: {}", 
                     activity.getId(), aiResponse, e);
            return createDefaultRecommendation(activity, "Unexpected error: " + e.getMessage());
        }
    }

    private Recommendation createDefaultRecommendation(Activity activity) {
        return createDefaultRecommendation(activity, "Unable to generate detailed analysis");
    }

    private Recommendation createDefaultRecommendation(Activity activity, String reason) {
        log.warn("Creating default recommendation for activity: {}. Reason: {}", activity.getId(), reason);
        
        return Recommendation.builder()
                .activityId(activity.getId())
                .userId(activity.getUserId())
                .activityType(activity.getType())
                .recommendation("Unable to generate detailed analysis. " + reason)
                .improvements(Collections.singletonList("Continue with your current routine and monitor your progress"))
                .suggestions(Arrays.asList(
                    "Consider consulting a fitness professional for personalized advice",
                    "Track your workouts consistently to identify patterns"
                ))
                .safety(Arrays.asList(
                        "Always warm up before exercise",
                        "Stay hydrated throughout your workout",
                        "Listen to your body and rest when needed",
                        "Cool down properly after exercise"
                ))
                .createdAt(LocalDateTime.now())
                .build();
    }

    private List<String> extractSafetyGuidelines(JsonNode safetyNode) {
        List<String> safety = new ArrayList<>();
        if (safetyNode.isArray()) {
            safetyNode.forEach(item -> {
                String safetyPoint = item.asText();
                if (!safetyPoint.trim().isEmpty()) {
                    safety.add(safetyPoint.trim());
                }
            });
        } else if (safetyNode.isTextual()) {
            // Handle case where safety is a single string instead of array
            safety.add(safetyNode.asText());
        }
        
        return safety.isEmpty() ?
                Arrays.asList("Follow general safety guidelines", "Consult healthcare provider if you have concerns") :
                safety;
    }

    private List<String> extractSuggestions(JsonNode suggestionsNode) {
        List<String> suggestions = new ArrayList<>();
        if (suggestionsNode.isArray()) {
            suggestionsNode.forEach(suggestion -> {
                String workout = suggestion.path("workout").asText("");
                String description = suggestion.path("description").asText("");
                
                if (!workout.isEmpty() && !description.isEmpty()) {
                    suggestions.add(String.format("%s: %s", workout, description));
                } else if (!workout.isEmpty()) {
                    suggestions.add(workout);
                } else if (!description.isEmpty()) {
                    suggestions.add(description);
                }
            });
        } else if (suggestionsNode.isTextual()) {
            // Handle case where suggestions is a single string
            suggestions.add(suggestionsNode.asText());
        }
        
        return suggestions.isEmpty() ?
                Collections.singletonList("Continue with your current routine and gradually increase intensity") :
                suggestions;
    }

    private List<String> extractImprovements(JsonNode improvementsNode) {
        List<String> improvements = new ArrayList<>();
        if (improvementsNode.isArray()) {
            improvementsNode.forEach(improvement -> {
                String area = improvement.path("area").asText("");
                String detail = improvement.path("recommendation").asText("");
                
                if (!area.isEmpty() && !detail.isEmpty()) {
                    improvements.add(String.format("%s: %s", area, detail));
                } else if (!area.isEmpty()) {
                    improvements.add(area);
                } else if (!detail.isEmpty()) {
                    improvements.add(detail);
                }
            });
        } else if (improvementsNode.isTextual()) {
            // Handle case where improvements is a single string
            improvements.add(improvementsNode.asText());
        }
        
        return improvements.isEmpty() ?
                Collections.singletonList("Focus on consistency and gradual progression") :
                improvements;
    }

    private void addAnalysisSection(StringBuilder fullAnalysis, JsonNode analysisNode, String key, String prefix) {
        JsonNode sectionNode = analysisNode.path(key);
        if (!sectionNode.isMissingNode() && !sectionNode.asText().trim().isEmpty()) {
            fullAnalysis.append(prefix)
                    .append(sectionNode.asText().trim())
                    .append("\n\n");
        }
    }

    private String createPromptForActivity(Activity activity) {
        return String.format("""
        You are a fitness AI assistant. Analyze this fitness activity and provide recommendations in the EXACT JSON format below.
        
        CRITICAL: Your response must be ONLY valid JSON with no additional text, explanations, or formatting.
        
        Required JSON format:
        {
          "analysis": {
            "overall": "Overall performance analysis (2-3 sentences)",
            "pace": "Pace analysis if applicable (1-2 sentences)",
            "heartRate": "Heart rate analysis if applicable (1-2 sentences)",
            "caloriesBurned": "Calorie burn analysis (1-2 sentences)"
          },
          "improvements": [
            {
              "area": "Specific area to improve",
              "recommendation": "Detailed recommendation for improvement"
            }
          ],
          "suggestions": [
            {
              "workout": "Suggested workout name",
              "description": "Detailed description of the workout"
            }
          ],
          "safety": [
            "Important safety guideline 1",
            "Important safety guideline 2"
          ]
        }

        Activity Data:
        - Type: %s
        - Duration: %d minutes  
        - Calories Burned: %d
        - Additional Metrics: %s
        
        Provide personalized analysis focusing on performance optimization, specific improvement areas, 
        next workout recommendations, and relevant safety guidelines for this activity type.
        
        Remember: Respond with ONLY the JSON object, no other text.
        """,
                activity.getType(),
                activity.getDuration(),
                activity.getCaloriesBurned(),
                activity.getAdditionalMetrics() != null ? activity.getAdditionalMetrics() : "None"
        );
    }
}