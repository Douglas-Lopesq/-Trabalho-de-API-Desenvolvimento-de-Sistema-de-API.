package br.edu.ifrn.chamados.mapper;

import br.edu.ifrn.chamados.dto.ChamadoRequest;
import br.edu.ifrn.chamados.dto.ChamadoResponse;
import br.edu.ifrn.chamados.model.Chamado;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring", uses = InteracaoMapper.class)
public interface ChamadoMapper {
    @Mapping(target = "solicitanteId", source = "solicitante.id")
    @Mapping(target = "solicitanteNome", source = "solicitante.nome")
    @Mapping(target = "categoriaId", source = "categoria.id")
    @Mapping(target = "categoriaNome", source = "categoria.nome")
    @Mapping(target = "setorId", source = "categoria.setor.id")
    @Mapping(target = "setorNome", source = "categoria.setor.nome")
    @Mapping(target = "tecnicoId", source = "tecnico.id")
    @Mapping(target = "tecnicoNome", source = "tecnico.nome")
    @Mapping(target = "interacoes", source = "interacoes")
    ChamadoResponse toResponse(Chamado chamado);

    List<ChamadoResponse> toResponseList(List<Chamado> chamados);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "dataAbertura", ignore = true)
    @Mapping(target = "dataFechamento", ignore = true)
    @Mapping(target = "solucao", ignore = true)
    @Mapping(target = "solicitante", ignore = true)
    @Mapping(target = "categoria", ignore = true)
    @Mapping(target = "tecnico", ignore = true)
    @Mapping(target = "interacoes", ignore = true)
    Chamado toEntity(ChamadoRequest request);
}
