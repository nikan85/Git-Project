
package service;

public class ExplainService {

    private final GroqService groqService;

    public ExplainService(GroqService groqService) {
        this.groqService = groqService;
    }

    public String explain(String failedCommand, String errorMessage) {

        String systemPrompt =
                "You are a helpful programming assistant. " +
                        "Explain the cause of the error and how to fix it in Persian. " +
                        "Your answer must contain at most three sentences. " +
                        "Be clear and beginner-friendly.";

        String userPrompt =
                "Failed command:\n" + failedCommand +
                        "\n\nError message:\n" + errorMessage +
                        "\n\nExplain why this command failed and how to fix it.";

        return groqService.sendMessage(systemPrompt, userPrompt).trim();
    }
}
