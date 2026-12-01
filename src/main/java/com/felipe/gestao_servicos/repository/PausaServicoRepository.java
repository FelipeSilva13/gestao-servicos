package com.felipe.gestao_servicos.repository;

import com.felipe.gestao_servicos.domain.PausaServico;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PausaServicoRepository extends JpaRepository<PausaServico, Long> {
    List<PausaServico> findByOrdemIdAndTenantIdOrderByInicioAsc(Long ordemId, Long tenantId);
    Optional<PausaServico> findFirstByOrdemIdAndTenantIdAndFimIsNullOrderByInicioDesc(Long ordemId, Long tenantId);
}
