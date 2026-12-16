import { clearSession, currentToken, type Session } from './session';
import axiosClient from './axiosClient';

export interface LoginPayload {
  username: string;
  password: string;
}

export interface RegisterPayload {
  username: string;
  email: string;
  password: string;
  role: string;
}

export const authService = {
  login: async (payload: LoginPayload): Promise<Session> => {
    return await axiosClient.post<LoginPayload, Session>('/api/users/login', payload);
  },

  register: async (payload: RegisterPayload): Promise<Omit<Session, 'token' | 'expiresAt'>> => {
    return await axiosClient.post<RegisterPayload, Omit<Session, 'token' | 'expiresAt'>>('/api/users/register', payload);
  },

  logout: clearSession,
  getToken: currentToken,
  isAuthenticated: () => !!currentToken(),
};
