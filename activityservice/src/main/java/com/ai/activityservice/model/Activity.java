package com.ai.activityservice.model;

import java.time.LocalDateTime;
import java.util.Map;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Document(collection = "activities")
public class Activity {

    @Id
    private String id;

    @Field("user_id")
    private String userId;

    private ActivityType type;

    private Integer duration; // in minutes (optional: add comment)

    @Field("calories_burned")
    private Integer caloriesBurned;

    @Field("start_time")
    private LocalDateTime startTime;

    @Field("additional_metrics")
    private Map<String, Object> additionalMetrics;

    @Field("created_at")
    @CreatedDate
    private LocalDateTime createdAt;

    @Field("updated_at")
    @LastModifiedDate
    private LocalDateTime updatedAt;
}
