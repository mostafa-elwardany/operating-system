package interpreter;

public interface InputProvider {
    

    String readInput(String prompt, String expectedType);

    default String readInput(String prompt) {
        return readInput(prompt, "any");
    }
}
