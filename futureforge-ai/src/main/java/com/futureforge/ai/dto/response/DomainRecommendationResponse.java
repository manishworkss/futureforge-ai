package com.futureforge.ai.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DomainRecommendationResponse {
    private Long id;
    private List<Domain> recommendations;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Domain {
        private String domainName;
        private String matchReasoning;
        private Integer matchPercentage;
        private List<String> topRoles;
    }
}
