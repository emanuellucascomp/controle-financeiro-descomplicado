package br.com.descomplicado.financas;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;

/** Verifica a inicialização HTTP real; persistência é validada separadamente pelo IT. */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
      "spring.autoconfigure.exclude=org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration,org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration,org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration"
    })
class FoundationApplicationTest {
  @Autowired TestRestTemplate http;

  @org.springframework.test.context.bean.override.mockito.MockitoBean
  br.com.descomplicado.financas.account.AccountRepository accounts;

  @org.springframework.test.context.bean.override.mockito.MockitoBean
  br.com.descomplicado.financas.account.MovementRepository movements;

  @org.springframework.test.context.bean.override.mockito.MockitoBean
  br.com.descomplicado.financas.account.TransferRepository transfers;

  @org.springframework.test.context.bean.override.mockito.MockitoBean
  br.com.descomplicado.financas.transaction.EntryRepository entries;

  @org.springframework.test.context.bean.override.mockito.MockitoBean
  br.com.descomplicado.financas.category.CategoryRepository categories;

  @org.springframework.test.context.bean.override.mockito.MockitoBean
  br.com.descomplicado.financas.shared.OperationGuard operations;

  @org.springframework.test.context.bean.override.mockito.MockitoBean
  br.com.descomplicado.financas.recurrence.RecurrenceRepository recurrences;

  @org.springframework.test.context.bean.override.mockito.MockitoBean
  br.com.descomplicado.financas.creditcard.CardRepository cardRepository;

  @org.springframework.test.context.bean.override.mockito.MockitoBean
  br.com.descomplicado.financas.creditcard.InvoiceRepository invoiceRepository;

  @org.springframework.test.context.bean.override.mockito.MockitoBean
  br.com.descomplicado.financas.creditcard.PurchaseRepository purchaseRepository;

  @org.springframework.test.context.bean.override.mockito.MockitoBean
  br.com.descomplicado.financas.creditcard.ChargeRepository chargeRepository;

  @org.springframework.test.context.bean.override.mockito.MockitoBean
  br.com.descomplicado.financas.financing.FinancingRepository financingRepository;

  @org.springframework.test.context.bean.override.mockito.MockitoBean
  br.com.descomplicado.financas.reserve.ReserveRepository reserveRepository;

  @org.springframework.test.context.bean.override.mockito.MockitoBean
  br.com.descomplicado.financas.reserve.ReserveMovementRepository reserveLedger;

  @org.junit.jupiter.api.BeforeEach
  void reserveDefaults() {
    org.mockito.Mockito.when(reserveLedger.total(org.mockito.ArgumentMatchers.any()))
        .thenReturn(br.com.descomplicado.financas.shared.Money.ZERO);
    org.mockito.Mockito.when(
            reserveLedger.reservedOnAccount(
                org.mockito.ArgumentMatchers.anyLong(), org.mockito.ArgumentMatchers.any()))
        .thenReturn(br.com.descomplicado.financas.shared.Money.ZERO);
  }

  @Test
  void applicationServesDashboardWithItsRealConfiguration() {
    var response = http.getForEntity("/dashboard", String.class);
    assertEquals(200, response.getStatusCode().value());
    assertTrue(response.getBody().contains("Sua casa, suas finanças"));
    assertTrue(
        response.getHeaders().getFirst("Content-Security-Policy").contains("default-src 'self'"));
  }

  @Test
  void healthEndpointIsAccessibleWithoutAuthentication() {
    var response = http.getForEntity("/actuator/health", String.class);
    assertEquals(200, response.getStatusCode().value());
    assertTrue(response.getBody().contains("UP"));
    assertFalse(response.getBody().contains("components"));
  }
}
