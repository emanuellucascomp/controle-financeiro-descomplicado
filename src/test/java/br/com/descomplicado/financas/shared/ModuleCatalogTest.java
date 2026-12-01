package br.com.descomplicado.financas.shared;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ModuleCatalogTest {
  private final ModuleCatalog catalog = new ModuleCatalog();

  @Test
  void navigationHasTwelveDistinctRoutesAndOnlySettingsInPhaseOne() {
    assertEquals(12, catalog.all().size());
    assertEquals(12, catalog.all().stream().map(ModuleCatalog.Module::path).distinct().count());
    assertEquals(1, catalog.all().stream().filter(module -> module.phase() == 1).count());
    assertTrue(catalog.find("inexistente").isEmpty());
  }
}
