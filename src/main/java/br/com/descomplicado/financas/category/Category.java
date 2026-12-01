package br.com.descomplicado.financas.category;

import br.com.descomplicado.financas.transaction.EntryKind;
import jakarta.persistence.*;

@Entity
@Table(name = "category")
public class Category {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Version private Long version;

  @Column(nullable = false, length = 80)
  private String name;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 10)
  private EntryKind kind;

  @Column(nullable = false, length = 7)
  private String color;

  @Column(nullable = false, length = 40)
  private String icon;

  @Column(nullable = false)
  private boolean active;

  protected Category() {}

  public Category(CategoryForm form) {
    update(form);
  }

  public void update(CategoryForm form) {
    name = form.getName().trim();
    kind = form.getKind();
    color = form.getColor();
    icon = form.getIcon();
    active = form.getActive();
  }

  public Long getId() {
    return id;
  }

  public Long getVersion() {
    return version;
  }

  public String getName() {
    return name;
  }

  public EntryKind getKind() {
    return kind;
  }

  public String getColor() {
    return color;
  }

  public String getIcon() {
    return icon;
  }

  public boolean isActive() {
    return active;
  }
}
