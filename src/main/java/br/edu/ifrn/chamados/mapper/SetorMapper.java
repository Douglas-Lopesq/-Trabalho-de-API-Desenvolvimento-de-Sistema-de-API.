package br.edu.ifrn.chamados.mapper;

import br.edu.ifrn.chamados.dto.SetorRequest;
import br.edu.ifrn.chamados.dto.SetorResponse;
import br.edu.ifrn.chamados.model.Setor;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

import java.util.List;

@Mapper(componentModel = "spring")
public interface SetorMapper {
    SetorResponse toResponse(Setor setor);
    List<SetorResponse> toResponseList(List<Setor> setores);

    @Mapping(target = "id", ignore = true)
    Setor toEntity(SetorRequest request);

    @Mapping(target = "id", ignore = true)
    void updateEntity(SetorRequest request, @MappingTarget Setor setor);
}
