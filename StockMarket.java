import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;


class MarketEvent {
    private String type;
    private String assetName;
    private double value;
    private String description;
    private LocalDateTime time;

    public MarketEvent(String type, String assetName, double value, String description) {
        this.type = type;
        this.assetName = assetName;
        this.value = value;
        this.description = description;
        this.time = LocalDateTime.now();
    }

    public String getType() { return type; }
    public String getAssetName() { return assetName; }
    public double getValue() { return value; }
    public String getDescription() { return description; }
    public LocalDateTime getTime() { return time; }

    @Override
    public String toString() {
        String t = time.format(DateTimeFormatter.ofPattern("HH:mm:ss"));
        return "[" + t + "] " + type + " | " + assetName + " | " + description;
    }
}

class PriceChangeEvent extends MarketEvent {
    private double oldPrice;
    private double newPrice;

    public PriceChangeEvent(String asset, double oldPrice, double newPrice) {
        super("PRICE_CHANGE", asset, newPrice,
            asset + ": цена изменилась с " + oldPrice + " до " + newPrice);
        this.oldPrice = oldPrice;
        this.newPrice = newPrice;
    }

    public double getOldPrice() { return oldPrice; }
    public double getNewPrice() { return newPrice; }
    public double getChangePercent() {
        return ((newPrice - oldPrice) / oldPrice) * 100;
    }
}

class ThresholdEvent extends MarketEvent {
    private String direction; // BUY или SELL

    public ThresholdEvent(String asset, double price, String direction) {
        super("THRESHOLD", asset, price,
            asset + ": достигнут уровень " + direction + " при цене " + price);
        this.direction = direction;
    }

    public String getDirection() { return direction; }
}

class MarketAlertEvent extends MarketEvent {
    public MarketAlertEvent(String indexName, double dropPercent) {
        super("MARKET_ALERT", indexName, dropPercent,
            "ВНИМАНИЕ! Индекс " + indexName + " упал на " + String.format("%.1f", dropPercent) + "%");
    }
}

class DividendEvent extends MarketEvent {
    private double dividendPerShare;

    public DividendEvent(String asset, double dividendPerShare) {
        super("DIVIDEND", asset, dividendPerShare,
            asset + ": объявлены дивиденды " + dividendPerShare + " за акцию");
        this.dividendPerShare = dividendPerShare;
    }

    public double getDividendPerShare() { return dividendPerShare; }
}


interface NotificationChannel {
    void send(String username, MarketEvent event);
}

class EmailNotification implements NotificationChannel {
    @Override
    public void send(String username, MarketEvent event) {
        System.out.println("  [EMAIL -> " + username + "] " + event.getDescription());
    }
}

class SMSNotification implements NotificationChannel {
    @Override
    public void send(String username, MarketEvent event) {
        // SMS короткое, поэтому обрезаем описание
        String shortMsg = event.getDescription();
        if (shortMsg.length() > 60) shortMsg = shortMsg.substring(0, 60) + "...";
        System.out.println("  [SMS -> " + username + "] " + shortMsg);
    }
}

class PushNotification implements NotificationChannel {
    @Override
    public void send(String username, MarketEvent event) {
        System.out.println("  [PUSH -> " + username + "]  " + event.getDescription());
    }
}


interface Observer {
    void update(MarketEvent event);
    String getName();
}


interface Subject {
    void attach(Observer o, String eventType);
    void detach(Observer o, String eventType);
    void notifyObservers(MarketEvent event);
}


class Stock implements Subject {
    private String ticker;
    private double currentPrice;
    private Map<String, List<Observer>> subscribers = new HashMap<>();
    private List<MarketEvent> history = new ArrayList<>();

    public Stock(String ticker, double startPrice) {
        this.ticker = ticker;
        this.currentPrice = startPrice;
    }

    @Override
    public void attach(Observer o, String eventType) {
        subscribers.computeIfAbsent(eventType, k -> new ArrayList<>()).add(o);
        System.out.println(o.getName() + " подписался на " + eventType + " для " + ticker);
    }

    @Override
    public void detach(Observer o, String eventType) {
        List<Observer> list = subscribers.get(eventType);
        if (list != null) {
            list.remove(o);
            System.out.println(o.getName() + " отписался от " + eventType + " для " + ticker);
        }
    }

    @Override
    public void notifyObservers(MarketEvent event) {
        history.add(event);
        List<Observer> list = subscribers.get(event.getType());
        if (list == null || list.isEmpty()) return;
        for (Observer o : list) {
            o.update(event);
        }
    }

    public void setPrice(double newPrice) {
        double old = currentPrice;
        currentPrice = newPrice;
        notifyObservers(new PriceChangeEvent(ticker, old, newPrice));

        double change = ((newPrice - old) / old) * 100;
        if (change <= -5) {
            notifyObservers(new ThresholdEvent(ticker, newPrice, "SELL"));
        } else if (change >= 5) {
            notifyObservers(new ThresholdEvent(ticker, newPrice, "BUY"));
        }
    }

    public void issueDividend(double amount) {
        notifyObservers(new DividendEvent(ticker, amount));
    }

    public List<MarketEvent> getHistory() { return history; }
    public String getTicker() { return ticker; }
    public double getCurrentPrice() { return currentPrice; }
}


// Приватный инвестор — получает только PRICE_CHANGE и THRESHOLD
class PrivateInvestor implements Observer {
    private String name;
    private NotificationChannel channel;
    private List<MarketEvent> myHistory = new ArrayList<>();

    public PrivateInvestor(String name, NotificationChannel channel) {
        this.name = name;
        this.channel = channel;
    }

    @Override
    public void update(MarketEvent event) {
        String type = event.getType();
        if (type.equals("PRICE_CHANGE") || type.equals("THRESHOLD")) {
            myHistory.add(event);
            channel.send(name, event);
        }
    }

    @Override
    public String getName() { return name; }

    public void printHistory() {
        System.out.println("\n--- История уведомлений для " + name + " ---");
        if (myHistory.isEmpty()) {
            System.out.println("  (пусто)");
        }
        for (MarketEvent e : myHistory) {
            System.out.println("  " + e);
        }
    }
}

class ProfessionalInvestor implements Observer {
    private String name;
    private NotificationChannel channel;
    private List<MarketEvent> myHistory = new ArrayList<>();

    public ProfessionalInvestor(String name, NotificationChannel channel) {
        this.name = name;
        this.channel = channel;
    }

    @Override
    public void update(MarketEvent event) {
        myHistory.add(event);
        channel.send(name, event);

        if (event instanceof PriceChangeEvent) {
            PriceChangeEvent pce = (PriceChangeEvent) event;
            if (Math.abs(pce.getChangePercent()) > 10) {
                System.out.println("  [СИГНАЛ для " + name + "] Резкое движение! " +
                    String.format("%.1f", pce.getChangePercent()) + "%");
            }
        }
    }

    @Override
    public String getName() { return name; }

    public void printHistory() {
        System.out.println("\n--- История уведомлений для " + name + " ---");
        if (myHistory.isEmpty()) {
            System.out.println("  (пусто)");
        }
        for (MarketEvent e : myHistory) {
            System.out.println("  " + e);
        }
    }
}

class FinancialAnalyst implements Observer {
    private String name;
    private NotificationChannel channel;
    private List<MarketEvent> myHistory = new ArrayList<>();

    public FinancialAnalyst(String name, NotificationChannel channel) {
        this.name = name;
        this.channel = channel;
    }

    @Override
    public void update(MarketEvent event) {
        myHistory.add(event);
        channel.send(name, event);

        if (event instanceof PriceChangeEvent) {
            PriceChangeEvent pce = (PriceChangeEvent) event;
            System.out.println("  [АНАЛИТИКА для " + name + "] Изменение: " +
                String.format("%.2f", pce.getChangePercent()) + "%" +
                ", объём: н/д, волатильность: н/д");
        } else if (event instanceof DividendEvent) {
            DividendEvent de = (DividendEvent) event;
            System.out.println("  [АНАЛИТИКА для " + name + "] Дивидендная доходность: " +
                String.format("%.2f", de.getDividendPerShare()) + " на акцию");
        }
    }

    @Override
    public String getName() { return name; }

    public void generateReport() {
        System.out.println("\n========= ОТЧЁТ АНАЛИТИКА: " + name + " =========");
        Map<String, Long> counts = new HashMap<>();
        for (MarketEvent e : myHistory) {
            counts.merge(e.getType(), 1L, Long::sum);
        }
        System.out.println("Всего событий получено: " + myHistory.size());
        for (Map.Entry<String, Long> entry : counts.entrySet()) {
            System.out.println("  " + entry.getKey() + ": " + entry.getValue() + " шт.");
        }
        System.out.println("===========================================");
    }
}


class MarketSystem {
    private List<Observer> globalSubscribers = new ArrayList<>();

    public void subscribeToAlerts(Observer o) {
        globalSubscribers.add(o);
        System.out.println(o.getName() + " подписался на глобальные рыночные алерты");
    }

    public void triggerMarketAlert(String indexName, double dropPercent) {
        MarketAlertEvent alert = new MarketAlertEvent(indexName, dropPercent);
        System.out.println("\n РЫНОЧНЫЙ АЛЕРТ: " + alert.getDescription());
        for (Observer o : globalSubscribers) {
            o.update(alert);
        }
    }
}


class Tests {

    static int passed = 0;
    static int failed = 0;

    static void assertEquals(String testName, Object expected, Object actual) {
        if (expected.equals(actual)) {
            System.out.println("  Succes " + testName);
            passed++;
        } else {
            System.out.println("  Error " + testName + " | ожидалось: " + expected + ", получили: " + actual);
            failed++;
        }
    }

    static void assertTrue(String testName, boolean condition) {
        if (condition) {
            System.out.println("  Succes: " + testName);
            passed++;
        } else {
            System.out.println("  Error: " + testName);
            failed++;
        }
    }

    static class FakeChannel implements NotificationChannel {
        List<String> received = new ArrayList<>();

        @Override
        public void send(String username, MarketEvent event) {
            received.add(event.getType());
        }
    }

    static void runAll() {
        System.out.println("\n========= ЗАПУСК ТЕСТОВ =========");

        testPriceChange();
        testThresholdTriggered();
        testUnsubscribe();
        testPrivateInvestorFiltering();
        testDividendEvent();
        testMarketAlert();
        testHistory();

        System.out.println("\nРезультат: " + passed + " прошло, " + failed + " упало");
        System.out.println("=================================");
    }

    static void testPriceChange() {
        System.out.println("\n[Тест 1] Уведомление об изменении цены");
        FakeChannel ch = new FakeChannel();
        PrivateInvestor user = new PrivateInvestor("Тестовый", ch);
        Stock s = new Stock("AAPL", 100.0);
        s.attach(user, "PRICE_CHANGE");
        s.setPrice(102.0);
        assertEquals("получено событие PRICE_CHANGE", "PRICE_CHANGE", ch.received.get(0));
    }

    static void testThresholdTriggered() {
        System.out.println("\n[Тест 2] Порог срабатывает при падении > 5%");
        FakeChannel ch = new FakeChannel();
        PrivateInvestor user = new PrivateInvestor("Тестовый", ch);
        Stock s = new Stock("TSLA", 200.0);
        s.attach(user, "PRICE_CHANGE");
        s.attach(user, "THRESHOLD");
        s.setPrice(185.0); // падение 7.5%
        assertTrue("есть событие THRESHOLD", ch.received.contains("THRESHOLD"));
    }

    static void testUnsubscribe() {
        System.out.println("\n[Тест 3] Отписка работает корректно");
        FakeChannel ch = new FakeChannel();
        PrivateInvestor user = new PrivateInvestor("Тестовый", ch);
        Stock s = new Stock("GOOG", 150.0);
        s.attach(user, "PRICE_CHANGE");
        s.setPrice(155.0);
        int countBefore = ch.received.size();
        s.detach(user, "PRICE_CHANGE");
        s.setPrice(160.0);
        assertEquals("после отписки уведомлений больше нет", countBefore, ch.received.size());
    }

    static void testPrivateInvestorFiltering() {
        System.out.println("\n[Тест 4] Приватный инвестор не получает MARKET_ALERT");
        FakeChannel ch = new FakeChannel();
        PrivateInvestor user = new PrivateInvestor("Тестовый", ch);
        MarketAlertEvent alert = new MarketAlertEvent("RTS", 6.5);
        user.update(alert);
        assertTrue("MARKET_ALERT отфильтрован", !ch.received.contains("MARKET_ALERT"));
    }

    static void testDividendEvent() {
        System.out.println("\n[Тест 5] Дивидендное событие приходит аналитику");
        FakeChannel ch = new FakeChannel();
        FinancialAnalyst analyst = new FinancialAnalyst("Аналитик", ch);
        Stock s = new Stock("SBER", 300.0);
        s.attach(analyst, "DIVIDEND");
        s.issueDividend(12.5);
        assertEquals("получено событие DIVIDEND", "DIVIDEND", ch.received.get(0));
    }

    static void testMarketAlert() {
        System.out.println("\n[Тест 6] Глобальный алерт доходит до подписчиков");
        FakeChannel ch = new FakeChannel();
        ProfessionalInvestor pro = new ProfessionalInvestor("Проф", ch);
        MarketSystem mkt = new MarketSystem();
        mkt.subscribeToAlerts(pro);
        mkt.triggerMarketAlert("MOEX", 7.2);
        assertEquals("получено событие MARKET_ALERT", "MARKET_ALERT", ch.received.get(0));
    }

    static void testHistory() {
        System.out.println("\n[Тест 7] История событий акции сохраняется");
        Stock s = new Stock("VK", 50.0);
        s.setPrice(52.0);
        s.setPrice(48.0); // -7.7% -> ещё и THRESHOLD
        s.issueDividend(2.0);
        assertTrue("в истории больше 2 событий", s.getHistory().size() >= 3);
    }
}


public class StockMarket {

    public static void main(String[] args) {

        System.out.println("===== Система биржевых уведомлений (паттерн Observer) =====\n");

        // каналы уведомлений
        NotificationChannel email = new EmailNotification();
        NotificationChannel sms = new SMSNotification();
        NotificationChannel push = new PushNotification();

        // пользователи
        PrivateInvestor ivan = new PrivateInvestor("Иван (приватный)", push);
        ProfessionalInvestor dmitry = new ProfessionalInvestor("Дмитрий (проф)", sms);
        FinancialAnalyst anna = new FinancialAnalyst("Анна (аналитик)", email);

        // акции
        Stock apple = new Stock("AAPL", 180.0);
        Stock sber = new Stock("SBER", 290.0);

        System.out.println("--- Подписки ---");
        apple.attach(ivan, "PRICE_CHANGE");
        apple.attach(ivan, "THRESHOLD");
        apple.attach(dmitry, "PRICE_CHANGE");
        apple.attach(dmitry, "THRESHOLD");
        apple.attach(anna, "PRICE_CHANGE");
        apple.attach(anna, "DIVIDEND");

        sber.attach(dmitry, "PRICE_CHANGE");
        sber.attach(anna, "PRICE_CHANGE");
        sber.attach(anna, "DIVIDEND");

        MarketSystem market = new MarketSystem();
        market.subscribeToAlerts(dmitry);
        market.subscribeToAlerts(anna);

        //  Сценарий 1: небольшое изменение цены AAPL
        System.out.println("\n--- Сценарий 1: небольшой рост AAPL ---");
        apple.setPrice(185.0);

        //  Сценарий 2: резкое падение -> срабатывает порог
        System.out.println("\n--- Сценарий 2: сильное падение AAPL (>5%) ---");
        apple.setPrice(170.0);

        //  Сценарий 3: Иван отписывается от AAPL
        System.out.println("\n--- Сценарий 3: Иван отписывается от PRICE_CHANGE ---");
        apple.detach(ivan, "PRICE_CHANGE");
        apple.setPrice(172.0);

        // Сценарий 4: дивиденды SBER
        System.out.println("\n--- Сценарий 4: дивиденды SBER ---");
        sber.issueDividend(14.5);

        // --- Сценарий 5: рыночный алерт
        System.out.println("\n--- Сценарий 5: обвал рынка ---");
        market.triggerMarketAlert("MOEX", 6.8);

        // --- Истории и отчёт ---
        ivan.printHistory();
        dmitry.printHistory();
        anna.generateReport();

        // --- Тесты ---
        Tests.runAll();
    }
}
