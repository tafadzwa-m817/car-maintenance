import { useRef, useState } from 'react';
import {
  Box,
  Button,
  Card,
  CardContent,
  IconButton,
  ImageList,
  ImageListItem,
  ImageListItemBar,
  Link,
  Stack,
  Typography,
} from '@mui/material';
import UploadFileIcon from '@mui/icons-material/UploadFile';
import DeleteIcon from '@mui/icons-material/Delete';
import InsertDriveFileIcon from '@mui/icons-material/InsertDriveFile';
import { api, errorMessage, openProtectedFile } from '../api/client';
import { useFetch } from '../hooks/useFetch';
import { ErrorAlert, Loading } from './StateViews';
import { dateTime } from '../format';
import type { Attachment, AttachmentOwnerType } from '../types';

/**
 * Files attached to one record. Downloads go through axios rather than a plain
 * link so the bearer token travels with the request; image previews are fetched
 * the same way and held as object URLs.
 */
export default function AttachmentsPanel({
  ownerType,
  ownerId,
  canUpload = true,
  title = 'Attachments',
}: {
  ownerType: AttachmentOwnerType;
  ownerId: number;
  canUpload?: boolean;
  title?: string;
}) {
  const fileInput = useRef<HTMLInputElement>(null);
  const [busy, setBusy] = useState(false);
  const [uploadError, setUploadError] = useState<string | null>(null);
  const [previews, setPreviews] = useState<Record<number, string>>({});

  const { data, loading, error, reload } = useFetch<Attachment[]>(
    () =>
      api
        .get('/api/attachments', { params: { ownerType, ownerId } })
        .then((r) => r.data)
        .then(async (items: Attachment[]) => {
          // Pull image bytes once so thumbnails render without a second click.
          const urls: Record<number, string> = {};
          for (const item of items.filter((a) => a.image)) {
            try {
              const blob = await api.get(item.downloadUrl, { responseType: 'blob' });
              urls[item.id] = URL.createObjectURL(blob.data as Blob);
            } catch {
              // A missing preview is not worth failing the whole panel over.
            }
          }
          setPreviews(urls);
          return items;
        }),
    [ownerType, ownerId],
  );

  const upload = async (file: File) => {
    setBusy(true);
    setUploadError(null);
    try {
      const form = new FormData();
      form.append('file', file);
      await api.post('/api/attachments', form, {
        params: { ownerType, ownerId },
        headers: { 'Content-Type': 'multipart/form-data' },
      });
      reload();
    } catch (e) {
      setUploadError(errorMessage(e));
    } finally {
      setBusy(false);
      if (fileInput.current) {
        fileInput.current.value = '';
      }
    }
  };

  const remove = async (id: number) => {
    if (!window.confirm('Delete this attachment?')) return;
    try {
      await api.delete(`/api/attachments/${id}`);
      reload();
    } catch (e) {
      alert(errorMessage(e));
    }
  };

  const images = (data ?? []).filter((a) => a.image);
  const documents = (data ?? []).filter((a) => !a.image);

  return (
    <Card variant="outlined">
      <CardContent>
        <Stack direction="row" alignItems="center" justifyContent="space-between" sx={{ mb: 1 }}>
          <Typography variant="subtitle1">{title}</Typography>
          {canUpload && (
            <>
              <input
                ref={fileInput}
                type="file"
                hidden
                onChange={(e) => {
                  const file = e.target.files?.[0];
                  if (file) upload(file);
                }}
              />
              <Button
                size="small"
                startIcon={<UploadFileIcon />}
                disabled={busy}
                onClick={() => fileInput.current?.click()}
              >
                {busy ? 'Uploading…' : 'Upload'}
              </Button>
            </>
          )}
        </Stack>

        {uploadError && <ErrorAlert error={uploadError} />}
        {error && <ErrorAlert error={error} />}

        {loading ? (
          <Loading label="Loading attachments…" />
        ) : (data ?? []).length === 0 ? (
          <Typography variant="body2" color="text.secondary">
            Nothing attached yet.
          </Typography>
        ) : (
          <Box>
            {images.length > 0 && (
              <ImageList cols={3} gap={8} sx={{ mb: 2 }}>
                {images.map((item) => (
                  <ImageListItem key={item.id}>
                    {previews[item.id] ? (
                      <img
                        src={previews[item.id]}
                        alt={item.caption ?? item.fileName}
                        loading="lazy"
                        style={{ borderRadius: 4, cursor: 'pointer' }}
                        onClick={() => openProtectedFile(item.downloadUrl)}
                      />
                    ) : (
                      <Box sx={{ height: 140, bgcolor: 'action.hover', borderRadius: 1 }} />
                    )}
                    <ImageListItemBar
                      title={item.fileName}
                      subtitle={item.uploadedByUsername}
                      actionIcon={
                        <IconButton sx={{ color: 'white' }} onClick={() => remove(item.id)}>
                          <DeleteIcon fontSize="small" />
                        </IconButton>
                      }
                    />
                  </ImageListItem>
                ))}
              </ImageList>
            )}

            <Stack spacing={1}>
              {documents.map((item) => (
                <Stack key={item.id} direction="row" spacing={1} alignItems="center">
                  <InsertDriveFileIcon fontSize="small" color="action" />
                  <Link
                    component="button"
                    variant="body2"
                    onClick={() => openProtectedFile(item.downloadUrl)}
                  >
                    {item.fileName}
                  </Link>
                  <Typography variant="caption" color="text.secondary">
                    {Math.max(1, Math.round(item.sizeBytes / 1024))} KB ·{' '}
                    {item.uploadedByUsername} · {dateTime(item.uploadedAt)}
                  </Typography>
                  <IconButton size="small" color="error" onClick={() => remove(item.id)}>
                    <DeleteIcon fontSize="small" />
                  </IconButton>
                </Stack>
              ))}
            </Stack>
          </Box>
        )}
      </CardContent>
    </Card>
  );
}
