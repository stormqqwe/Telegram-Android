package org.telegram.messenger.plugins;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** Plugins shipped with The Gram. Each is a plain {@link GramPlugin}. */
public final class BuiltinPlugins {

    private BuiltinPlugins() {
    }

    public static List<GramPlugin> all() {
        List<GramPlugin> plugins = new ArrayList<>();
        plugins.add(new DicePlugin());
        plugins.add(new QuotePlugin());
        plugins.add(new CalcPlugin());
        plugins.add(new EchoPlugin());
        plugins.add(new WeatherPlugin());
        plugins.add(new HelpPlugin());
        plugins.add(new AutoResponderPlugin());
        return plugins;
    }

    private abstract static class Base implements GramPlugin {
        private final String id;
        private final String name;
        private final String version;
        private final String description;

        Base(String id, String name, String version, String description) {
            this.id = id;
            this.name = name;
            this.version = version;
            this.description = description;
        }

        @Override
        public String id() {
            return id;
        }

        @Override
        public String name() {
            return name;
        }

        @Override
        public String version() {
            return version;
        }

        @Override
        public String description() {
            return description;
        }
    }

    /** /dice — random dice roll. */
    static class DicePlugin extends Base {
        private final Random random = new Random();

        DicePlugin() {
            super("dice", "Кубик", "1.0", "Команда /dice бросает кубик от 1 до 6.");
        }

        @Override
        public String onCommand(PluginContext ctx, PluginMessageEvent event, String command, String args) {
            if ("dice".equals(command) || "roll".equals(command) || "кубик".equals(command)) {
                int value = 1 + random.nextInt(6);
                return "🎲 Выпало: " + value;
            }
            return null;
        }
    }

    /** /quote — a random quote. */
    static class QuotePlugin extends Base {
        private static final String[] QUOTES = {
                "«Дорога в тысячу миль начинается с одного шага.» — Лао-цзы",
                "«Лучший день, чтобы посадить дерево, был 20 лет назад. Второй лучший — сегодня.»",
                "«Не бойся медлить, бойся остановиться.»",
                "«Самое трудное — начать. Дальше проще.»",
                "«Кто хочет — ищет возможности, кто не хочет — причины.»",
                "«Маленькие шаги каждый день дают большой результат.»"
        };
        private final Random random = new Random();

        QuotePlugin() {
            super("quote", "Цитаты", "1.0", "Команда /quote показывает случайную цитату.");
        }

        @Override
        public String onCommand(PluginContext ctx, PluginMessageEvent event, String command, String args) {
            if ("quote".equals(command) || "цитата".equals(command)) {
                return QUOTES[random.nextInt(QUOTES.length)];
            }
            return null;
        }
    }

    /** /calc 2+2*3 — arithmetic expression evaluator. */
    static class CalcPlugin extends Base {

        CalcPlugin() {
            super("calc", "Калькулятор", "1.0", "Команда /calc <выражение>, например: /calc 2+2*3");
        }

        @Override
        public String onCommand(PluginContext ctx, PluginMessageEvent event, String command, String args) {
            if (!"calc".equals(command) && !"вычислить".equals(command)) {
                return null;
            }
            if (args == null || args.trim().isEmpty()) {
                return "Напишите выражение после /calc, например: /calc (2+3)*4";
            }
            try {
                double value = new Parser(args.replace(',', '.')).parse();
                String result = value == Math.rint(value) ? String.valueOf((long) value) : String.format(Locale.US, "%.6f", value).replaceAll("0+$", "").replaceAll("\\.$", "");
                return args + " = " + result;
            } catch (Exception e) {
                return "Не получилось вычислить: " + args;
            }
        }

        private static class Parser {
            private final String input;
            private int pos;

            Parser(String input) {
                this.input = input;
            }

            double parse() {
                double value = parseExpression();
                skipSpaces();
                if (pos != input.length()) {
                    throw new IllegalArgumentException("trailing characters");
                }
                return value;
            }

            private double parseExpression() {
                double value = parseTerm();
                while (true) {
                    skipSpaces();
                    if (match('+')) {
                        value += parseTerm();
                    } else if (match('-')) {
                        value -= parseTerm();
                    } else {
                        return value;
                    }
                }
            }

            private double parseTerm() {
                double value = parseFactor();
                while (true) {
                    skipSpaces();
                    if (match('*')) {
                        value *= parseFactor();
                    } else if (match('/')) {
                        double divisor = parseFactor();
                        if (divisor == 0) {
                            throw new IllegalArgumentException("division by zero");
                        }
                        value /= divisor;
                    } else {
                        return value;
                    }
                }
            }

            private double parseFactor() {
                skipSpaces();
                if (match('-')) {
                    return -parseFactor();
                }
                if (match('+')) {
                    return parseFactor();
                }
                if (match('(')) {
                    double value = parseExpression();
                    skipSpaces();
                    if (!match(')')) {
                        throw new IllegalArgumentException("missing )");
                    }
                    return value;
                }
                int start = pos;
                while (pos < input.length() && (Character.isDigit(input.charAt(pos)) || input.charAt(pos) == '.')) {
                    pos++;
                }
                if (start == pos) {
                    throw new IllegalArgumentException("number expected");
                }
                return Double.parseDouble(input.substring(start, pos));
            }

            private boolean match(char c) {
                if (pos < input.length() && input.charAt(pos) == c) {
                    pos++;
                    return true;
                }
                return false;
            }

            private void skipSpaces() {
                while (pos < input.length() && Character.isWhitespace(input.charAt(pos))) {
                    pos++;
                }
            }
        }
    }

    /** /echo text — repeats the text back. */
    static class EchoPlugin extends Base {

        EchoPlugin() {
            super("echo", "Эхо", "1.0", "Команда /echo <текст> повторяет текст.");
        }

        @Override
        public String onCommand(PluginContext ctx, PluginMessageEvent event, String command, String args) {
            if ("echo".equals(command)) {
                return args == null || args.isEmpty() ? "Эхо: ..." : args;
            }
            return null;
        }
    }

    /** /weather — deterministic demo forecast (no network request). */
    static class WeatherPlugin extends Base {

        WeatherPlugin() {
            super("weather", "Погода", "1.0", "Команда /weather [город] показывает демо-прогноз.");
        }

        @Override
        public String onCommand(PluginContext ctx, PluginMessageEvent event, String command, String args) {
            if (!"weather".equals(command) && !"погода".equals(command)) {
                return null;
            }
            String city = args == null || args.trim().isEmpty() ? "ваш город" : args.trim();
            int seed = Math.abs(city.toLowerCase(Locale.ROOT).hashCode());
            int temp = -5 + seed % 31;
            String[] conditions = {"ясно", "переменная облачность", "облачно", "лёгкий дождь", "ветрено"};
            String condition = conditions[seed % conditions.length];
            int wind = 2 + seed % 12;
            return "🌤 " + city + ": " + temp + "°C, " + condition + ", ветер " + wind + " м/с.\n(демо-данные, без сети)";
        }
    }

    /** /plugins — lists commands of the enabled plugins. */
    static class HelpPlugin extends Base {

        HelpPlugin() {
            super("help", "Справка по плагинам", "1.0", "Команда /plugins показывает доступные команды плагинов.");
        }

        @Override
        public String onCommand(PluginContext ctx, PluginMessageEvent event, String command, String args) {
            if (!"plugins".equals(command) && !"плагины".equals(command)) {
                return null;
            }
            return "Плагины The Gram:\n"
                    + "/dice — кубик\n"
                    + "/quote — случайная цитата\n"
                    + "/calc 2+2*3 — калькулятор\n"
                    + "/echo текст — эхо\n"
                    + "/weather город — погода (демо)\n"
                    + "/plugins — эта справка\n"
                    + "Вкл/выкл и внешние плагины: Настройки → Плагины The Gram";
        }
    }

    /**
     * Optional auto-replies to incoming messages. Disabled by default;
     * enable it in Settings → Плагины The Gram.
     */
    static class AutoResponderPlugin extends Base {

        AutoResponderPlugin() {
            super("autoresponder", "Автоответчик", "1.0", "Отвечает на входящие вопросы и приветствия (выключен по умолчанию).");
        }

        @Override
        public String onIncomingMessage(PluginContext ctx, PluginMessageEvent event) {
            if (event.text == null) {
                return null;
            }
            String text = event.text.trim().toLowerCase(Locale.ROOT);
            if (text.contains("привет")) {
                return "Привет! 👋";
            }
            if (text.endsWith("?")) {
                return "Хороший вопрос. Отвечу чуть позже.";
            }
            if (text.contains("пока") || text.contains("до свидания")) {
                return "До встречи! 👋";
            }
            return null;
        }
    }
}
