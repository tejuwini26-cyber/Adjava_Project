package codex2;

public class CodexMain {
    public static void main(String[] args) {
        try {
            Class<?> webAppClass = Class.forName("codex2.CodexWebApp");
            webAppClass.getMethod("main", String[].class).invoke(null, (Object) args);
        } catch (Exception e) {
            System.err.println("CodexWebApp could not start.");
            System.err.println("Make sure CodexWebApp.java is inside src/codex2, then refresh and clean the Eclipse project.");
            e.printStackTrace();
        }
    }
}
