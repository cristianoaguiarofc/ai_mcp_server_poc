package com.example.ai_mcp_server_poc.services;

import org.springframework.stereotype.Service;

@Service
public class ScoreService {

    public int calculate(String cpf) {
        String digits = cpf.replaceAll("[^\\d]", "");
        int seed = 0;
        for (int i = 0; i < digits.length(); i++) {
            seed += Character.getNumericValue(digits.charAt(i)) * (i + 1);
        }
        return (seed * 37 + 113) % 1001;
    }
}
