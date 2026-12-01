package br.com.descomplicado.financas.shared;

public class BusinessException extends RuntimeException {
  public BusinessException(String message) {
    super(message);
  }
}
