
package com.example.financial_engine_service.service;

import com.example.financial_engine_service.dto.FinancialAnalysisResponse;
import com.example.financial_engine_service.dto.FinancialDashboardResponse;
import com.example.financial_engine_service.dto.FinancialProjectionResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@Transactional(readOnly = true)
public class FinancialDashboardService {

    private final FinancialAnalysisQueryService analysisQueryService;
    private final RetirementAndScenarioService retirementAndScenarioService;

    public FinancialDashboardService(
            FinancialAnalysisQueryService analysisQueryService,
            RetirementAndScenarioService retirementAndScenarioService) {

        this.analysisQueryService = analysisQueryService;
        this.retirementAndScenarioService = retirementAndScenarioService;
    }

    public FinancialDashboardResponse getMyDashboard(Long userId) {

        Optional<FinancialAnalysisResponse> latestAnalysisOptional =
                analysisQueryService.findLatestCompletedAnalysis(userId);

        // New customer or no completed analysis yet.
        if (latestAnalysisOptional.isEmpty()) {
            return new FinancialDashboardResponse(
                    null,
                    List.of()
            );
        }

        FinancialAnalysisResponse latestAnalysis =
                latestAnalysisOptional.get();

        // Retrieve projections belonging to the latest completed analysis.
        List<FinancialProjectionResponse> projections =
                retirementAndScenarioService.getMyProjections(
                        userId,
                        latestAnalysis.id()
                );

        return new FinancialDashboardResponse(
                latestAnalysis,
                projections
        );
    }
}
