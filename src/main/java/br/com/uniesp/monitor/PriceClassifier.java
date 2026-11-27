package br.com.uniesp.monitor;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class PriceClassifier {
  private PriceClassifier() {}
  public record Result(String classification, String icon, BigDecimal percent) {}
  public static Result compare(BigDecimal current, BigDecimal previous) {
    if (current == null || current.signum() <= 0) return new Result("Pendente", "⚠", null);
    if (previous == null) return new Result("Novo", "＋", null);
    BigDecimal change = current.subtract(previous).multiply(new BigDecimal("100"))
        .divide(previous, 2, RoundingMode.HALF_UP);
    if (change.signum() > 0) return new Result("Aumentou", "↑", change);
    if (change.signum() < 0) return new Result("Diminuiu", "↓", change);
    return new Result("Sem alteração", "→", BigDecimal.ZERO.setScale(2));
  }
}
