package br.com.descomplicado.financas.category;

import br.com.descomplicado.financas.transaction.EntryKind;
import jakarta.validation.constraints.*;
import java.util.UUID;

public class CategoryForm {
  @NotBlank
  @Size(max = 80)
  private String name;

  @NotNull private EntryKind kind = EntryKind.EXPENSE;

  @NotBlank
  @Pattern(regexp = "#[0-9a-fA-F]{6}")
  private String color = "#176b50";

  @NotBlank
  @Pattern(regexp = "[a-z0-9-]{1,40}")
  private String icon = "tags";

  @NotNull private Boolean active = true;

  private Long version = 0L;
  @NotNull private UUID operationId = UUID.randomUUID();

  public String getName() {
    return name;
  }

  public void setName(String value) {
    this.name = value;
  }

  public EntryKind getKind() {
    return kind;
  }

  public void setKind(EntryKind value) {
    this.kind = value;
  }

  public String getColor() {
    return color;
  }

  public void setColor(String value) {
    this.color = value;
  }

  public String getIcon() {
    return icon;
  }

  public void setIcon(String value) {
    this.icon = value;
  }

  public Boolean getActive() {
    return active;
  }

  public void setActive(Boolean value) {
    this.active = value;
  }

  public Long getVersion() {
    return version;
  }

  public void setVersion(Long value) {
    this.version = value;
  }

  public UUID getOperationId() {
    return operationId;
  }

  public void setOperationId(UUID value) {
    this.operationId = value;
  }
}
