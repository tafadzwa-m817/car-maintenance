import { Box, Card, CardContent, Stack, Typography } from '@mui/material';
import type { ReactNode } from 'react';

export default function StatCard({
  label,
  value,
  icon,
  color = 'primary.main',
}: {
  label: string;
  value: ReactNode;
  icon?: ReactNode;
  color?: string;
}) {
  return (
    <Card sx={{ height: '100%' }}>
      <CardContent>
        <Stack direction="row" alignItems="center" justifyContent="space-between">
          <Box>
            <Typography variant="body2" color="text.secondary">
              {label}
            </Typography>
            <Typography variant="h4" sx={{ fontWeight: 600, mt: 0.5 }}>
              {value}
            </Typography>
          </Box>
          {icon && (
            <Stack sx={{ color, fontSize: 40 }} justifyContent="center">
              {icon}
            </Stack>
          )}
        </Stack>
      </CardContent>
    </Card>
  );
}
