package br.com.descomplicado.financas.transaction;

public enum PaymentMethod {
  PIX("Pix"),
  BANK_TRANSFER("Transferência bancária"),
  CASH("Dinheiro"),
  BOLETO("Boleto"),
  DEBIT("Débito"),
  OTHER("Outro");
  private final String label;

  PaymentMethod(String label) {
    this.label = label;
  }

  public String getLabel() {
    return label;
  }
}
