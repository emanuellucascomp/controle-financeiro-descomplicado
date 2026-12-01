package br.com.descomplicado.financas.transaction;

public enum EntryStatus {
  PENDING("Pendente"),
  COMPLETED("Realizado"),
  CANCELLED("Cancelado");
  private final String label;

  EntryStatus(String label) {
    this.label = label;
  }

  public String getLabel() {
    return label;
  }
}
