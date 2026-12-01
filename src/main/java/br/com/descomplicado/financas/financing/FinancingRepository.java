package br.com.descomplicado.financas.financing;

import org.springframework.data.jpa.repository.JpaRepository;

public interface FinancingRepository extends JpaRepository<FinancingContract, Long> {}
