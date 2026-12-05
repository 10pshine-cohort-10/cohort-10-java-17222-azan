import { Navigate } from 'react-router-dom';
import { isTokenValid } from '../Utils/auth';

const ProtectedRoute = ({ children }) => {
  if (!isTokenValid()) {
    return <Navigate to="/login" replace />;
  }

  return children;
};

export default ProtectedRoute;
