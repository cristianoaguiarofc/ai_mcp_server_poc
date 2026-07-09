package com.example.ai_mcp_server_poc.tools;

import com.example.ai_mcp_server_poc.models.ScoreResponse;
import com.example.ai_mcp_server_poc.services.ScoreService;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

public class ScoreTools {

    private final ScoreService scoreService;

    public ScoreTools(ScoreService scoreService) {
        this.scoreService = scoreService;
    }

    @Tool(
        name = "get_score",
        description = "Consulta o score de crédito de um CPF. Retorna um valor entre 0 e 1000."
    )
    public ScoreResponse getScore(
        @ToolParam(description = "CPF do cliente (apenas dígitos ou formatado com pontos e traço)")
        String cpf
    ) {
        int score = scoreService.calculate(cpf);
        return new ScoreResponse(cpf, score);
    }
}
