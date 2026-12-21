package com.mycompany.myapp.service.mapper;

import com.mycompany.myapp.domain.EtablissementSante;
import com.mycompany.myapp.domain.Region;
import com.mycompany.myapp.service.dto.EtablissementSanteDTO;
import com.mycompany.myapp.service.dto.RegionDTO;
import org.mapstruct.*;

/**
 * Mapper for the entity {@link EtablissementSante} and its DTO {@link EtablissementSanteDTO}.
 */
@Mapper(componentModel = "spring")
public interface EtablissementSanteMapper extends EntityMapper<EtablissementSanteDTO, EtablissementSante> {
    @Mapping(target = "region", source = "region", qualifiedByName = "regionNom")
    EtablissementSanteDTO toDto(EtablissementSante s);

    @Named("regionNom")
    @BeanMapping(ignoreByDefault = true)
    @Mapping(target = "id", source = "id")
    @Mapping(target = "nom", source = "nom")
    RegionDTO toDtoRegionNom(Region region);
}
