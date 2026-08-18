import {
  Button,
  Card,
  Chip,
  List,
  ListItem,
  ListItemText,
  Stack,
  Typography,
} from '@mui/material';
import DoneAllIcon from '@mui/icons-material/DoneAll';
import { api } from '../api/client';
import { useFetch } from '../hooks/useFetch';
import { PageHeader, Loading, ErrorAlert } from '../components/StateViews';
import { dateTime } from '../format';
import type { Notification } from '../types';

export default function NotificationsPage() {
  const { data, loading, error, reload } = useFetch<Notification[]>(
    () => api.get('/api/notifications').then((r) => r.data),
    [],
  );

  const markRead = async (id: number) => {
    await api.post(`/api/notifications/${id}/read`);
    reload();
  };
  const markAll = async () => {
    await api.post('/api/notifications/read-all');
    reload();
  };

  return (
    <>
      <PageHeader
        title="Notifications"
        action={
          <Button startIcon={<DoneAllIcon />} onClick={markAll} variant="outlined">
            Mark all read
          </Button>
        }
      />
      {error && <ErrorAlert error={error} />}
      {loading ? (
        <Loading />
      ) : (
        <Card>
          <List>
            {(data ?? []).length === 0 && (
              <ListItem>
                <ListItemText primary="No notifications" />
              </ListItem>
            )}
            {(data ?? []).map((n) => (
              <ListItem
                key={n.id}
                divider
                secondaryAction={
                  !n.read && (
                    <Button size="small" onClick={() => markRead(n.id)}>
                      Mark read
                    </Button>
                  )
                }
                sx={{ bgcolor: n.read ? 'transparent' : 'action.hover' }}
              >
                <ListItemText
                  primary={
                    <Stack direction="row" spacing={1} alignItems="center">
                      <Typography fontWeight={n.read ? 400 : 600}>{n.title}</Typography>
                      <Chip size="small" label={n.type} variant="outlined" />
                    </Stack>
                  }
                  secondary={`${n.message} · ${dateTime(n.createdAt)}`}
                />
              </ListItem>
            ))}
          </List>
        </Card>
      )}
    </>
  );
}
