package com.ai.aiservice.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.ai.aiservice.model.Recommendation;
import com.ai.aiservice.repository.RecommendationRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class RecommendationService {

    private final RecommendationRepository recommendationRepository;

    public List<Recommendation> getUserRecommendations(String userId) {
        return recommendationRepository.findByUserId(userId);
    }
    
    public Recommendation getActivityRecommendation(String activityId) {
        return recommendationRepository.findByActivityId(activityId)
        		.orElseThrow(()-> new RuntimeException("No recommendation found this activity: " + activityId));
    }
}
