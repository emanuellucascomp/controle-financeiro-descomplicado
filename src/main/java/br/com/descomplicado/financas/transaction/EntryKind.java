package br.com.descomplicado.financas.transaction;

public enum EntryKind {
  INCOME("Receita"),
  EXPENSE("Despesa");
  private final String label;

  EntryKind(String label) {
    this.label = label;
  }

  public String getLabel() {
    return label;
  }
}
