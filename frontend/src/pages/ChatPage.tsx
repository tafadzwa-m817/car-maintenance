import { useEffect, useRef, useState } from 'react';
import {
  Box,
  Button,
  Card,
  Divider,
  IconButton,
  List,
  ListItemButton,
  ListItemText,
  Stack,
  TextField,
  Typography,
} from '@mui/material';
import SendIcon from '@mui/icons-material/Send';
import AddIcon from '@mui/icons-material/Add';
import { api, errorMessage } from '../api/client';
import { PageHeader, ErrorAlert } from '../components/StateViews';
import { dateTime } from '../format';
import type { ChatChannel, ChatMessage } from '../types';

export default function ChatPage() {
  const [channels, setChannels] = useState<ChatChannel[]>([]);
  const [active, setActive] = useState<ChatChannel | null>(null);
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [text, setText] = useState('');
  const [err, setErr] = useState<string | null>(null);
  const bottomRef = useRef<HTMLDivElement>(null);

  const loadChannels = async () => {
    try {
      const { data } = await api.get<ChatChannel[]>('/api/chat/channels');
      setChannels(data);
      if (!active && data.length) setActive(data[0]);
    } catch (e) {
      setErr(errorMessage(e));
    }
  };

  useEffect(() => {
    loadChannels();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  // Poll messages for the active channel every 4s (REST-based live update).
  useEffect(() => {
    if (!active) return;
    let stop = false;
    const load = async () => {
      try {
        const { data } = await api.get<ChatMessage[]>(`/api/chat/channels/${active.id}/messages`);
        if (!stop) setMessages(data);
      } catch {
        /* ignore transient poll errors */
      }
    };
    load();
    const timer = setInterval(load, 4000);
    return () => {
      stop = true;
      clearInterval(timer);
    };
  }, [active]);

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages]);

  const send = async () => {
    if (!active || !text.trim()) return;
    try {
      await api.post(`/api/chat/channels/${active.id}/messages`, { content: text });
      setText('');
      const { data } = await api.get<ChatMessage[]>(`/api/chat/channels/${active.id}/messages`);
      setMessages(data);
    } catch (e) {
      setErr(errorMessage(e));
    }
  };

  const createChannel = async () => {
    const name = window.prompt('Channel name');
    if (!name) return;
    try {
      await api.post('/api/chat/channels', { name });
      loadChannels();
    } catch (e) {
      setErr(errorMessage(e));
    }
  };

  return (
    <>
      <PageHeader title="Team Chat" subtitle="Channels update live (polling)." />
      {err && <ErrorAlert error={err} />}
      <Stack direction={{ xs: 'column', md: 'row' }} spacing={2} sx={{ height: '70vh' }}>
        <Card sx={{ width: { md: 260 }, flexShrink: 0, display: 'flex', flexDirection: 'column' }}>
          <Stack direction="row" alignItems="center" justifyContent="space-between" sx={{ p: 1.5 }}>
            <Typography variant="subtitle1">Channels</Typography>
            <IconButton size="small" onClick={createChannel}>
              <AddIcon fontSize="small" />
            </IconButton>
          </Stack>
          <Divider />
          <List sx={{ overflowY: 'auto', flexGrow: 1 }}>
            {channels.map((c) => (
              <ListItemButton key={c.id} selected={active?.id === c.id} onClick={() => setActive(c)}>
                <ListItemText primary={`# ${c.name}`} secondary={c.description} />
              </ListItemButton>
            ))}
          </List>
        </Card>

        <Card sx={{ flexGrow: 1, display: 'flex', flexDirection: 'column' }}>
          <Box sx={{ p: 1.5 }}>
            <Typography variant="subtitle1">{active ? `# ${active.name}` : 'Select a channel'}</Typography>
          </Box>
          <Divider />
          <Box sx={{ flexGrow: 1, overflowY: 'auto', p: 2 }}>
            {messages.map((m) => (
              <Box key={m.id} sx={{ mb: 1.5 }}>
                <Typography variant="caption" color="text.secondary">
                  {m.senderName} · {dateTime(m.createdAt)}
                </Typography>
                <Typography>{m.content}</Typography>
              </Box>
            ))}
            <div ref={bottomRef} />
          </Box>
          <Divider />
          <Stack direction="row" spacing={1} sx={{ p: 1.5 }}>
            <TextField
              fullWidth
              size="small"
              placeholder="Type a message…"
              value={text}
              onChange={(e) => setText(e.target.value)}
              onKeyDown={(e) => {
                if (e.key === 'Enter' && !e.shiftKey) {
                  e.preventDefault();
                  send();
                }
              }}
              disabled={!active}
            />
            <Button variant="contained" endIcon={<SendIcon />} onClick={send} disabled={!active}>
              Send
            </Button>
          </Stack>
        </Card>
      </Stack>
    </>
  );
}
