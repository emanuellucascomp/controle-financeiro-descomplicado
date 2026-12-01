package br.com.descomplicado.financas.account;

public enum AccountType {
  CHECKING("Conta corrente"),
  SAVINGS("Poupança"),
  CASH("Dinheiro em espécie"),
  PAYMENT("Conta de pagamento"),
  INVESTMENT("Investimento");
  private final String label;

  AccountType(String label) {
    this.label = label;
  }

  public String getLabel() {
    return label;
  }
}
