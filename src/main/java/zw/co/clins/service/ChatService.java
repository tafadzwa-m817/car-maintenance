package zw.co.clins.service;

import zw.co.clins.dto.ChannelRequest;
import zw.co.clins.dto.MessageRequest;
import zw.co.clins.entity.ChatChannel;
import zw.co.clins.entity.ChatMessage;
import zw.co.clins.exception.BadRequestException;
import zw.co.clins.exception.ResourceNotFoundException;
import zw.co.clins.repository.ChatChannelRepository;
import zw.co.clins.repository.ChatMessageRepository;
import zw.co.clins.security.UserPrincipal;
import org.springframework.data.domain.PageRequest;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class ChatService {

    private final ChatChannelRepository channelRepository;
    private final ChatMessageRepository messageRepository;
    private final SimpMessagingTemplate messagingTemplate;

    public ChatService(ChatChannelRepository channelRepository,
                       ChatMessageRepository messageRepository,
                       SimpMessagingTemplate messagingTemplate) {
        this.channelRepository = channelRepository;
        this.messageRepository = messageRepository;
        this.messagingTemplate = messagingTemplate;
    }

    @Transactional(readOnly = true)
    public List<ChatChannel> listChannels() {
        return channelRepository.findAll();
    }

    @Transactional
    public ChatChannel createChannel(ChannelRequest request) {
        if (channelRepository.existsByName(request.name())) {
            throw new BadRequestException("Channel already exists: " + request.name());
        }
        ChatChannel c = new ChatChannel();
        c.setName(request.name());
        c.setDescription(request.description());
        return channelRepository.save(c);
    }

    /** Most recent {@code limit} messages, returned oldest-first for display. */
    @Transactional(readOnly = true)
    public List<ChatMessage> messages(Long channelId, int limit) {
        requireChannel(channelId);
        List<ChatMessage> recent = messageRepository
                .findByChannelIdOrderByCreatedAtDesc(channelId, PageRequest.of(0, limit));
        List<ChatMessage> ordered = new ArrayList<>(recent);
        ordered.sort((a, b) -> a.getCreatedAt().compareTo(b.getCreatedAt()));
        return ordered;
    }

    /** Persists a message from the given sender and broadcasts it live to subscribers. */
    @Transactional
    public ChatMessage postMessage(Long channelId, UserPrincipal sender, MessageRequest request) {
        requireChannel(channelId);

        ChatMessage m = new ChatMessage();
        m.setChannelId(channelId);
        m.setSenderUserId(sender.getId());
        m.setSenderName(sender.getUser().getFullName());
        m.setContent(request.content());
        ChatMessage saved = messageRepository.save(m);

        messagingTemplate.convertAndSend("/topic/channels/" + channelId, saved);
        return saved;
    }

    private void requireChannel(Long channelId) {
        if (!channelRepository.existsById(channelId)) {
            throw new ResourceNotFoundException("Channel not found: " + channelId);
        }
    }
}
