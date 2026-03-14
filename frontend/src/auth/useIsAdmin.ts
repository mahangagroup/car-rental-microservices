import { useAuth } from "./AuthContext";
export const useIsAdmin = () => {
  const { roles } = useAuth();
  return roles?.includes("ADMIN");
};
