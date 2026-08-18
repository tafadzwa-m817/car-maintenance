import type { ReactElement } from 'react';
import { Navigate, useLocation } from 'react-router-dom';
import { Box, Typography } from '@mui/material';
import { useAuth } from '../auth/AuthContext';
import type { Role } from '../types';

export default function ProtectedRoute({
  children,
  roles,
}: {
  children: ReactElement;
  roles?: Role[];
}) {
  const { user, hasRole } = useAuth();
  const location = useLocation();

  if (!user) {
    return <Navigate to="/login" replace />;
  }

  // The server refuses every other endpoint until the password is changed, so
  // sending the user anywhere else would only show them a wall of errors.
  if (user.mustChangePassword && location.pathname !== '/profile') {
    return <Navigate to="/profile" replace />;
  }
  if (roles && !hasRole(...roles)) {
    return (
      <Box sx={{ p: 6, textAlign: 'center' }}>
        <Typography variant="h6">403 — Access denied</Typography>
        <Typography color="text.secondary">
          You don't have permission to view this page.
        </Typography>
      </Box>
    );
  }
  return children;
}
