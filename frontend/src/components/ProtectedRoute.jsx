import React from 'react';
import { Navigate, useLocation } from 'react-router-dom';
import authService from '../services/authService';

const ProtectedRoute = ({ children, requireAdmin = false, allowGuest = true }) => {
  const location = useLocation();
  const user = authService.getCurrentUser();

  if (!allowGuest && (!user || user.isGuest)) {
    return <Navigate to="/login" state={{ from: location }} replace />;
  }

  if (requireAdmin && (!user || user.isGuest || user.role !== 'ADMIN')) {
    return <Navigate to="/dashboard" replace />;
  }

  return children;
};

export default ProtectedRoute;
