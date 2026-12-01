package br.com.descomplicado.financas.shared;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "installation_metadata")
public class InstallationMetadata {
  @Id private Long id;

  @Column(name = "schema_label", nullable = false, length = 80)
  private String schemaLabel;

  protected InstallationMetadata() {}

  public Long getId() {
    return id;
  }

  public String getSchemaLabel() {
    return schemaLabel;
  }
}
