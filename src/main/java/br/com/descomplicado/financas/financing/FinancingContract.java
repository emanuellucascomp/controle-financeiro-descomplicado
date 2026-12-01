package br.com.descomplicado.financas.financing;

import br.com.descomplicado.financas.shared.Money;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "financing_contract")
public class FinancingContract {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false, length = 160)
  private String description;

  @Column(name = "total_nominal", nullable = false, precision = 19, scale = 2)
  private BigDecimal totalNominal;

  @Column(nullable = false)
  private int installments;

  @Column(name = "first_due_date", nullable = false)
  private LocalDate firstDueDate;

  protected FinancingContract() {}

  public FinancingContract(FinancingForm f) {
    description = f.getDescription().trim();
    totalNominal = Money.positive(f.getTotalNominal());
    installments = f.getInstallments();
    firstDueDate = f.getFirstDueDate();
  }

  public Long getId() {
    return id;
  }

  public String getDescription() {
    return description;
  }

  public BigDecimal getTotalNominal() {
    return totalNominal;
  }

  public int getInstallments() {
    return installments;
  }

  public LocalDate getFirstDueDate() {
    return firstDueDate;
  }
}
