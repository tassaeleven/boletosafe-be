package com.example.boletoriskengine.service;

import com.example.boletoriskengine.domain.Alerta;
import com.example.boletoriskengine.domain.AnaliseRisco;
import com.example.boletoriskengine.domain.Beneficiario;
import com.example.boletoriskengine.domain.Boleto;
import com.example.boletoriskengine.dto.AlertaResponse;
import com.example.boletoriskengine.exception.AlertaNaoEncontradoException;
import com.example.boletoriskengine.repository.AlertaRepository;
import com.example.boletoriskengine.repository.AnaliseRiscoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class AlertaService {

    // status usado na exclusão: o alerta some da listagem, mas continua no banco
    // (a regra de reincidência de alerta ALTO e a auditoria dependem desse histórico)
    public static final String STATUS_EXCLUIDO = "EXCLUIDO";

    private final AlertaRepository alertaRepository;
    private final AnaliseRiscoRepository analiseRiscoRepository;

    public AlertaService(AlertaRepository alertaRepository,
                         AnaliseRiscoRepository analiseRiscoRepository) {
        this.alertaRepository = alertaRepository;
        this.analiseRiscoRepository = analiseRiscoRepository;
    }

    // GET /api/v1/boleto/alertas — usado pelo AlertaStore (httpResource) do frontend
    public List<AlertaResponse> listar(Long usuarioId, String status) {
        List<Alerta> alertas = (status != null && !status.isBlank())
                ? alertaRepository.findByAnaliseRiscoUsuarioIdAndStatus(usuarioId, status)
                : alertaRepository.findByAnaliseRiscoUsuarioIdAndStatusNot(usuarioId, STATUS_EXCLUIDO);

        List<AlertaResponse> todas = alertas.stream().map(this::paraResponse).toList();

        // boleto idêntico analisado mais de uma vez: mantém só a primeira análise
        Map<String, Long> primeiraAnalise = new HashMap<>();
        for (AlertaResponse a : todas) {
            primeiraAnalise.merge(chaveDoBoleto(a), a.analiseRiscoId(), Math::min);
        }

        return todas.stream()
                .filter(a -> a.analiseRiscoId().equals(primeiraAnalise.get(chaveDoBoleto(a))))
                .toList();
    }

    // DELETE /api/v1/boleto/analises/{analiseRiscoId}/alertas
    // Exclui (oculta) todos os alertas do boleto desse card, do usuário logado.
    @Transactional
    public int excluirDoBoleto(Long usuarioId, Long analiseRiscoId) {
        AnaliseRisco analise = analiseRiscoRepository.findById(analiseRiscoId)
                .filter(a -> usuarioId.equals(a.getUsuarioId()))
                .orElseThrow(() -> new AlertaNaoEncontradoException("Alerta não encontrado"));

        // mesmo boleto analisado mais de uma vez: oculta os alertas de todas as análises dele,
        // senão o card reapareceria com o alerta da análise seguinte
        List<Alerta> alvos = analise.getBoleto() != null
                ? alertaRepository.findByUsuarioEBoleto(usuarioId, analise.getBoleto().getLinhaDigitavel())
                : alertaRepository.findByAnaliseRiscoId(analiseRiscoId);

        Instant agora = Instant.now();
        for (Alerta alerta : alvos) {
            alerta.setStatus(STATUS_EXCLUIDO);
            alerta.setResolvidoEm(agora);
        }
        alertaRepository.saveAll(alvos);
        return alvos.size();
    }

    private String chaveDoBoleto(AlertaResponse a) {
        return a.linhaDigitavel() + "|" + a.valor().stripTrailingZeros().toPlainString()
                + "|" + a.vencimento();
    }

    private AlertaResponse paraResponse(Alerta alerta) {
        AnaliseRisco analise = alerta.getAnaliseRisco();
        Boleto boleto = analise.getBoleto();
        Beneficiario beneficiario = analise.getBeneficiario();

        return new AlertaResponse(
                alerta.getId(),
                analise.getId(),
                alerta.getTipo(),
                alerta.getDescricao(),
                alerta.getSeveridade(),
                alerta.getStatus(),
                alerta.getCriadoEm(),
                boleto != null ? boleto.getLinhaDigitavel() : null,
                beneficiario != null ? beneficiario.getRazaoSocial() : null,
                beneficiario != null ? beneficiario.getCnpjCpf() : null,
                analise.getValorInformado(),
                analise.getVencimentoInformado(),
                analise.getScoreTotal(),
                analise.getNivelRisco().name(),
                analise.getTitulo()
        );
    }
}