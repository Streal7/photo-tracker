import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class OrderFileStorage {
    Path path = Path.of("orders.txt");

    public static String encode(Order order) {
        List<String> paymentParts = new ArrayList<>();
        List<String> stageParts = new ArrayList<>();
        for (Payment payment : order.getPayments()) {
            paymentParts.add(String.format("%d,%s", payment.getAmount(), payment.getDate()));
        }
        for (Stage stage : order.getStages()) {
            if (stage.getStatus() == StageStatus.NOT_STARTED) {
                continue;
            }
            stageParts.add(String.format("%s-%s-%d", stage.getType().name(), stage.getStatus().name(), stage.getActualMinutes()));
        }
        String payments = String.join(";", paymentParts);
        String stages = String.join(";", stageParts);
        return String.format("%s|%s|%s|%s|%s|%s|%s|%s|%s", order.getClient(),
                order.getShootType().name(),
                order.getDateTimeShoot().toString(),
                order.getHours(),
                order.getPrice(),
                order.getShotFrames(),
                order.getSelectedFrames(),
                payments,
                stages
        );
    }

    public static Order decode(String line) {
        String[] fields = line.split("\\|", -1);
        if (fields.length != 5 && fields.length != 7 && fields.length != 8 && fields.length != 9) {
            throw new IllegalArgumentException(
                    "Ожидалось 5 или 7 полей заказа, получено " + fields.length);
        }
        String client = fields[0];
        ShootType shootType = ShootType.valueOf(fields[1]);
        LocalDateTime dateTime = LocalDateTime.parse(fields[2]);
        double hours = Double.parseDouble(fields[3]);
        int price = Integer.parseInt(fields[4]);
        Order order = new Order(client, shootType, dateTime, hours, price);
        if (fields.length == 7 || fields.length == 8 || fields.length == 9) {
            int shotFrames = Integer.parseInt(fields[5]);
            int selectedFrames = Integer.parseInt(fields[6]);
            if ((shotFrames < 0) || (selectedFrames < 0)) {
                throw new IllegalArgumentException("Значения не могут быть меньше нуля");
            }
            if ((shotFrames == 0) && (selectedFrames > 0)) {
                throw new IllegalArgumentException("Отобранных кадров не может быть больше, чем отснятых");
            }
            if (shotFrames > 0) {
                order.setShotFrames(shotFrames);
            }
            if (selectedFrames > 0) {
                order.setSelectedFrames(selectedFrames);
            }
        }
        if ((fields.length == 8 || fields.length == 9) && !fields[7].isEmpty()) {
            for (String paymentText : fields[7].split(";", -1)) {
                String[] paymentAmountText = paymentText.split(",", -1);
                if (paymentAmountText.length != 2) {
                    throw new IllegalArgumentException("Платёж должен содержать сумму и дату");
                }
                order.addPayment(Integer.parseInt(paymentAmountText[0]), LocalDate.parse(paymentAmountText[1]));
            }
        }
        if (fields.length == 9 && !fields[8].isEmpty()) {
            for (String stagesText : fields[8].split(";", -1)) {
                String[] stagesTextByFields = stagesText.split("-", -1);
                if (stagesTextByFields.length != 3) {
                    throw new IllegalArgumentException("Этап должен содержать тип, статус и время выполнения");
                }
                Stage currentStage = order.getStage(StageType.valueOf(stagesTextByFields[0]));
                StageStatus status = StageStatus.valueOf(stagesTextByFields[1]);
                int minutes = Integer.parseInt(stagesTextByFields[2]);
                if ((status == StageStatus.IN_PROGRESS) && minutes == 0) {
                    currentStage.start();
                } else if (status == StageStatus.DONE && minutes > 0) {
                    currentStage.start();
                    currentStage.finish(minutes);
                } else {
                    throw new IllegalArgumentException("Ошибка формата этапов");
                }
            }
        }


        return order;
    }

    public static void saveToFile(Path path, List<Order> orders) throws IOException {
        List<String> lines = new ArrayList<>();
        for (Order order : orders) {
            lines.add(encode(order));
        }
        Files.write(path, lines);
    }

    public static List<Order> loadFromFile(Path path) throws IOException {
        List<String> lines = Files.readAllLines(path);
        List<Order> orders = new ArrayList<>();
        for (String line : lines) {
            orders.add(decode(line));
        }
        return orders;
    }
}
