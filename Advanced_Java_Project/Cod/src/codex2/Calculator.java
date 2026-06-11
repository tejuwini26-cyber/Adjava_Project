package codex2;

public class Calculator {
    public static double evaluate(String input) {
        if (input == null || input.trim().isEmpty()) {
            throw new IllegalArgumentException("Expression is empty");
        }

        return new Parser(input).parse();
    }

    private static class Parser {
        private final String input;
        private int position = -1;
        private int currentChar;

        Parser(String input) {
            this.input = input;
        }

        double parse() {
            nextChar();
            double result = parseExpression();

            if (position < input.length()) {
                throw new IllegalArgumentException("Unexpected character: " + (char) currentChar);
            }

            return result;
        }

        private void nextChar() {
            currentChar = ++position < input.length()
                    ? input.charAt(position)
                    : -1;
        }

        private boolean eat(int charToEat) {
            while (currentChar == ' ') {
                nextChar();
            }

            if (currentChar == charToEat) {
                nextChar();
                return true;
            }

            return false;
        }

        private double parseExpression() {
            double result = parseTerm();

            while (true) {
                if (eat('+')) {
                    result += parseTerm();
                } else if (eat('-')) {
                    result -= parseTerm();
                } else {
                    return result;
                }
            }
        }

        private double parseTerm() {
            double result = parsePower();

            while (true) {
                if (eat('*')) {
                    result *= parsePower();
                } else if (eat('/')) {
                    double divisor = parsePower();

                    if (divisor == 0) {
                        throw new ArithmeticException("Division by zero");
                    }

                    result /= divisor;
                } else {
                    return result;
                }
            }
        }

        private double parsePower() {
            double result = parseFactor();

            if (eat('^')) {
                result = Math.pow(result, parsePower());
            }

            return result;
        }

        private double parseFactor() {
            if (eat('+')) {
                return parseFactor();
            }

            if (eat('-')) {
                return -parseFactor();
            }

            double result;
            int startPosition = position;

            if (eat('(')) {
                result = parseExpression();

                if (!eat(')')) {
                    throw new IllegalArgumentException("Missing closing bracket");
                }
            } else if (Character.isDigit(currentChar) || currentChar == '.') {
                while (Character.isDigit(currentChar) || currentChar == '.') {
                    nextChar();
                }

                result = Double.parseDouble(input.substring(startPosition, position));
            } else if (Character.isLetter(currentChar)) {
                while (Character.isLetter(currentChar)) {
                    nextChar();
                }

                String name = input.substring(startPosition, position).toLowerCase();

                if (name.equals("pi")) {
                    result = Math.PI;
                } else if (name.equals("e")) {
                    result = Math.E;
                } else {
                    result = parseFunction(name);
                }
            } else {
                throw new IllegalArgumentException("Unexpected character: " + (char) currentChar);
            }

            if (eat('%')) {
                result = result / 100.0;
            }

            return result;
        }

        private double parseFunction(String name) {
            if (!eat('(')) {
                throw new IllegalArgumentException("Function requires brackets: " + name + "(...)");
            }

            double value = parseExpression();

            if (!eat(')')) {
                throw new IllegalArgumentException("Missing closing bracket for function: " + name);
            }

            switch (name) {
                case "sqrt":
                    if (value < 0) {
                        throw new ArithmeticException("Square root of negative number");
                    }
                    return Math.sqrt(value);

                case "sin":
                    return Math.sin(Math.toRadians(value));

                case "cos":
                    return Math.cos(Math.toRadians(value));

                case "tan":
                    return Math.tan(Math.toRadians(value));

                case "log":
                    if (value <= 0) {
                        throw new ArithmeticException("Log requires positive number");
                    }
                    return Math.log10(value);

                case "ln":
                    if (value <= 0) {
                        throw new ArithmeticException("Natural log requires positive number");
                    }
                    return Math.log(value);

                case "abs":
                    return Math.abs(value);

                default:
                    throw new IllegalArgumentException("Unknown function: " + name);
            }
        }
    }
}
