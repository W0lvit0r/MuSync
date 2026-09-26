import React from "react";
import ReactDOM from "react-dom/client";
import App from "./App";
import { AuthProvider } from "./context/AuthContext";
import { AudioProvider } from "./context/AudioContext";

// Fix SockJS expecting a Node global
window.global = window;

ReactDOM.createRoot(document.getElementById("root") as HTMLElement).render(
  <React.StrictMode>
    <AudioProvider>
      <AuthProvider>
        <App />
      </AuthProvider>
    </AudioProvider>
  </React.StrictMode>,
);
