package grep.teum.domain.game.forge.service;

import grep.teum.domain.game.forge.dto.response.ForgeCatalogResponse;
import grep.teum.domain.game.forge.mapper.ForgeCatalogMapper;
import org.springframework.stereotype.Service;

/**
 * 대장간 규칙표. 규칙은 코드에 있는 상수라 서버가 떠 있는 동안 바뀌지 않으므로 한 번만 만든다.
 */
@Service
public class ForgeCatalogService {

    private final ForgeCatalogResponse catalog;

    public ForgeCatalogService(ForgeCatalogMapper forgeCatalogMapper) {
        this.catalog = forgeCatalogMapper.toResponse();
    }

    public ForgeCatalogResponse getCatalog() {
        return catalog;
    }
}
