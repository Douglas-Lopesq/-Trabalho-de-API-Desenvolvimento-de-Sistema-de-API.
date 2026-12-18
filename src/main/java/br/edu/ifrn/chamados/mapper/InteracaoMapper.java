package br.edu.ifrn.chamados.mapper;

import br.edu.ifrn.chamados.dto.InteracaoResponse;
import br.edu.ifrn.chamados.model.Interacao;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface InteracaoMapper {
    @Mapping(target = "autorId", source = "autor.id")
    @Mapping(target = "autorNome", source = "autor.nome")
    InteracaoResponse toResponse(Interacao interacao);
    List<InteracaoResponse> toResponseList(List<Interacao> interacoes);
}
