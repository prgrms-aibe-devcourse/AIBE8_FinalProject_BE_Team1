package grep.teum.domain.keyword.listener;

import grep.teum.domain.keyword.dto.KeywordRegisteredEvent;
import grep.teum.domain.keyword.service.KeywordService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
public class KeywordMatcherListener {

    private final KeywordService keywordService;

    @TransactionalEventListener
    public void handle(KeywordRegisteredEvent event) {
        keywordService.loadMatcher();
    }
}
