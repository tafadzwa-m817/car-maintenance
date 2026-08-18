package zw.co.clins.repository;

import zw.co.clins.entity.ChatChannel;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChatChannelRepository extends JpaRepository<ChatChannel, Long> {
    boolean existsByName(String name);
}
