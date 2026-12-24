
package view;

import service.GroqService;

public class GroqConnectionTest {

    public static void main(String[] args) {

        GroqService groqService = new GroqService();

        String response = groqService.sendMessage(
                "You are a helpful assistant. Reply briefly.",
                "Say: Groq connection is working."
        );

        System.out.println("Groq response:");
        System.out.println(response);
    }
}
