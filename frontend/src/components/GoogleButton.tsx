import { useEffect, useRef } from "react";
import { useLocation, useNavigate } from "react-router-dom";
import { isAxiosError } from "axios";
import { toast } from "sonner";
import axiosClient from "@/api/axiosClient";
import { saveSession, type Session } from "@/api/session";

interface GoogleId {
  initialize(options: { client_id: string, callback: (data: { credential: string }) => void }): void;
  renderButton(element: HTMLElement, options: { theme: string, size: string }): void;
}

const clientId = import.meta.env.VITE_GOOGLE_CLIENT_ID;
export default function GoogleButton() {
  const ref = useRef<HTMLDivElement>(null);
  const navigate = useNavigate();
  const { state } = useLocation();
  useEffect(() => {
    if (!clientId || !ref.current) return;
    const host = ref.current;
    let active = true;
    const render = () => {
      const id = (window as Window & { google?: { accounts: { id: GoogleId } } }).google?.accounts.id;
      if (!id || !active) return;
      id.initialize({
        client_id: clientId,
        callback: async ({ credential }) => {
          if (!active) return;
          try {
            const session = await axiosClient.post<unknown, Session>("/api/users/google", { credential });
            if (!active) return;
            saveSession(session);
            navigate(state?.from ?? "/");
          } catch (error) {
            toast.error(isAxiosError(error) && error.response?.status === 409
              ? "Email đã có tài khoản. Vui lòng đăng nhập bằng mật khẩu."
              : "Không thể đăng nhập Google. Vui lòng thử lại.");
          }
        },
      });
      id.renderButton(host, { theme: "outline", size: "large" });
    };
    const script = document.createElement("script");
    if ("google" in window) render();
    else {
      script.src = "https://accounts.google.com/gsi/client";
      script.async = true;
      script.onload = render;
      script.onerror = () => { if (active) host.textContent = "Tạm thời không thể tải Google."; };
      document.head.append(script);
    }
    return () => { active = false; script.remove(); host.replaceChildren(); };
  }, [navigate, state]);
  return clientId ? <div className="mt-5 flex justify-center" ref={ref} /> : null;
}
