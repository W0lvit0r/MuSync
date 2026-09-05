import { Client, StompSubscription } from "@stomp/stompjs";
import { SERVER_URL_WS } from "@/config";

let client: Client | null = null;
let isConnected = false;
let connectedCallbacks: (() => void)[] = [];

export function connect(campaignId: number) {
  if (client && client.active) {
    console.warn("⚠️ Campaign socket already connected.");
    return;
  }

  isConnected = false;

  client = new Client({
    webSocketFactory: () => new WebSocket(`${SERVER_URL_WS}/ws`),
    reconnectDelay: 5000,
    debug: (msg) => console.log(msg),
    onConnect: () => {
      console.log(`✅ Campaign socket connected (campaign ${campaignId}).`);
      isConnected = true;
      const callbacks = connectedCallbacks;
      connectedCallbacks = [];
      callbacks.forEach((cb) => cb());
    },
    onStompError: (frame) => {
      console.error("❌ STOMP error:", frame);
    },
    onDisconnect: () => {
      console.log("🔌 Campaign socket disconnected.");
      isConnected = false;
    },
  });

  client.activate();
}

export function disconnect() {
  if (client && client.active) {
    client.deactivate();
    console.log("🔌 Deactivated campaign socket.");
  }
  client = null;
  isConnected = false;
  connectedCallbacks = [];
}

export function onceConnected(cb: () => void) {
  if (isConnected) {
    cb();
  } else {
    connectedCallbacks.push(cb);
  }
}

export function subscribe(
  topic: string,
  cb: (msg: any) => void,
): () => void {
  let subscription: StompSubscription | null = null;
  let cancelled = false;

  onceConnected(() => {
    if (cancelled) return;
    subscription =
      client?.subscribe(topic, (message) => {
        let parsed;
        try {
          parsed =
            typeof message.body === "string"
              ? JSON.parse(message.body)
              : message.body;
        } catch {
          console.error("❌ Failed to parse STOMP message:", message.body);
          return;
        }
        cb(parsed);
      }) ?? null;
  });

  return () => {
    cancelled = true;
    subscription?.unsubscribe();
  };
}

export function send(destination: string, body: unknown) {
  if (client && client.connected) {
    client.publish({ destination, body: JSON.stringify(body) });
  } else {
    console.error(
      "⚠️ Tried to send message, but campaign socket is not connected!",
    );
  }
}
