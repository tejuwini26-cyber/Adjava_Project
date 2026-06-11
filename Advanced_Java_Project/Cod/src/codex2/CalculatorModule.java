package codex2;

public class CalculatorModule {
    public String calculate(String expression) {
        if (expression == null || expression.trim().isEmpty()) {
            return "Usage: calc <expression>";
        }
        return expression + " = " + new Parser(expression).parse();
    }

    private static class Parser {
        private final String input;
        private int pos = -1;
        private int ch;

        Parser(String input) { this.input = input; }

        double parse() {
            next();
            double value = expression();
            if (pos < input.length()) throw new IllegalArgumentException("Unexpected: " + (char) ch);
            return value;
        }

        private void next() { ch = ++pos < input.length() ? input.charAt(pos) : -1; }

        private boolean eat(int c) {
            while (ch == ' ') next();
            if (ch == c) { next(); return true; }
            return false;
        }

        private double expression() {
            double value = term();
            while (true) {
                if (eat('+')) value += term();
                else if (eat('-')) value -= term();
                else return value;
            }
        }

        private double term() {
            double value = factor();
            while (true) {
                if (eat('*')) value *= factor();
                else if (eat('/')) {
                    double divisor = factor();
                    if (divisor == 0) throw new ArithmeticException("Division by zero");
                    value /= divisor;
                } else return value;
            }
        }

        private double factor() {
            if (eat('+')) return factor();
            if (eat('-')) return -factor();
            double value;
            int start = pos;
            if (eat('(')) {
                value = expression();
                if (!eat(')')) throw new IllegalArgumentException("Missing closing bracket");
            } else if ((ch >= '0' && ch <= '9') || ch == '.') {
                while ((ch >= '0' && ch <= '9') || ch == '.') next();
                value = Double.parseDouble(input.substring(start, pos));
            } else {
                throw new IllegalArgumentException("Unexpected: " + (char) ch);
            }
            if (eat('%')) value /= 100.0;
            return value;
        }
    }
}