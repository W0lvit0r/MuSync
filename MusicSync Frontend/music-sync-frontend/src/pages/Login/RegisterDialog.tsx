import { useState } from "react";

import { register } from "@/services/authService";
import { UserCreateDTO } from "@/types/AuthTypes";

interface RegisterDialogProps {
  open: boolean;
  onClose: () => void;
  onCreate: () => void;
}

export default function RegisterDialog({
  open,
  onClose,
  onCreate,
}: RegisterDialogProps) {
  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const [email, setEmail] = useState("");
  const [inviteCode, setInviteCode] = useState("");
  const [error, setError] = useState("");

  if (!open) return null;

  const handleRegister = async () => {
    const credentials: UserCreateDTO = {
      name: username,
      email: email,
      loginCode: password,
      inviteCode: inviteCode,
      campaignIds: [],
    };
    try {
      const result = await register(credentials);
      if (result) {
        setUsername("");
        setPassword("");
        setEmail("");
        setInviteCode("");
        onCreate();
      } else {
        setError("No registration possible. Check invite code.");
      }
    } catch (error) {
      setError("Invalid credentials or network error.");
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/70">
      <div className="flex items-center justify-center bg-[#0B0B0B] text-[#EDEDED]">
        <div className="w-full max-w-sm border border-black bg-[#151515] p-8 shadow-[inset_0_1px_0_rgba(255,255,255,0.05)]">
          <h1 className="mb-6 text-center text-3xl tracking-wide">
            Create an Account
          </h1>

          {error && (
            <div className="mb-4 border border-red-900 bg-[#220000] px-3 py-2 text-sm text-red-400">
              {error}
            </div>
          )}

          <div className="mb-4">
            <label className="mb-1 block text-sm tracking-wide text-[#EDEDED]">
              Username
            </label>
            <input
              type="text"
              className="w-text-[#EDEDED] full border border-black bg-[#111111] px-3 py-2 text-[#EDEDED] shadow-[inset_0_1px_0_rgba(255,255,255,0.05)] outline-none focus:bg-[#1A1A1A]"
              value={username}
              onChange={(e) => setUsername(e.target.value)}
            />
          </div>

          <div className="mb-6">
            <label className="mb-1 block text-sm tracking-wide text-[#EDEDED]">
              Password
            </label>
            <input
              type="password"
              className="w-full border border-black bg-[#111111] px-3 py-2 text-[#EDEDED] shadow-[inset_0_1px_0_rgba(255,255,255,0.05)] outline-none focus:bg-[#1A1A1A]"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
            />
          </div>

          <div className="mb-6">
            <label className="mb-1 block text-sm tracking-wide text-[#EDEDED]">
              Email
            </label>
            <input
              type="text"
              className="w-full border border-black bg-[#111111] px-3 py-2 text-[#EDEDED] shadow-[inset_0_1px_0_rgba(255,255,255,0.05)] outline-none focus:bg-[#1A1A1A]"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
            />
          </div>

          <div className="mb-6">
            <label className="mb-1 block text-sm tracking-wide text-[#EDEDED]">
              Invite Code
            </label>
            <input
              type="text"
              className="w-full border border-black bg-[#111111] px-3 py-2 text-[#EDEDED] shadow-[inset_0_1px_0_rgba(255,255,255,0.05)] outline-none focus:bg-[#1A1A1A]"
              value={inviteCode}
              onChange={(e) => setInviteCode(e.target.value)}
            />
          </div>

          <button
            onClick={handleRegister}
            className="w-full border border-black bg-[#1E1E1E] py-2 text-lg tracking-wide text-[#EDEDED] shadow-[inset_0_-2px_0_rgba(0,0,0,0.6)] transition-colors hover:bg-[#2A2A2A]"
          >
            Register
          </button>

          <button
            onClick={onClose}
            className="border border-black bg-[#111111] px-4 py-2 text-[#EDEDED] shadow-[inset_0_-2px_0_rgba(0,0,0,0.6)] hover:bg-[#1E1E1E]"
          >
            Cancel
          </button>
        </div>
      </div>
    </div>
  );
}
