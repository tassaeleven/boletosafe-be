package com.example.boletoriskengine.repository;

import com.example.boletoriskengine.domain.Alerta;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface AlertaRepository extends JpaRepository<Alerta, Long> {
    List<Alerta> findByStatus(String status);

    List<Alerta> findByAnaliseRiscoUsuarioId(Long usuarioId);

    List<Alerta> findByAnaliseRiscoUsuarioIdAndStatus(Long usuarioId, String status);

    // lista "todos": tudo do usuário, menos o que ele excluiu
    List<Alerta> findByAnaliseRiscoUsuarioIdAndStatusNot(Long usuarioId, String status);

    // alertas de uma análise específica
    List<Alerta> findByAnaliseRiscoId(Long analiseRiscoId);

    // todos os alertas do mesmo boleto (a mesma linha pode ter sido analisada mais de uma vez)
    @Query("""
        select al from Alerta al
        where al.analiseRisco.usuarioId = :usuarioId
        and al.analiseRisco.boleto.linhaDigitavel = :linhaDigitavel
    """)
    List<Alerta> findByUsuarioEBoleto(@Param("usuarioId") Long usuarioId,
                                      @Param("linhaDigitavel") String linhaDigitavel);

    // usada pela regra de reincidencia: beneficiario ja teve alerta ALTO?
    @Query("""
        select count(al) > 0 from Alerta al
        where al.analiseRisco.beneficiario.id = :beneficiarioId
        and al.severidade = 'ALTA'
    """)
    boolean existeAlertaAltoParaBeneficiario(@Param("beneficiarioId") Long beneficiarioId);
}