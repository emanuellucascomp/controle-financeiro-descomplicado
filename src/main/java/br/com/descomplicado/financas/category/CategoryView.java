package br.com.descomplicado.financas.category;

import br.com.descomplicado.financas.transaction.EntryKind;

public record CategoryView(
    Long id, String name, EntryKind kind, String color, String icon, boolean active) {}
