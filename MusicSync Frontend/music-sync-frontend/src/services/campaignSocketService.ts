import { Client, StompSubscription } from "@stomp/stompjs";
import { SERVER_URL_WS } from "@/config";

interface ConnectHandler {
  id: number;
  run: () => void;
}

let client: Client | null = null;
let isConnected = false;
let nextHandlerId = 0;
let connectHandlers: ConnectHandler[] = [];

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
      // Snapshot before running: a handler's own side effects may register
      // (or remove) another handler, which must not affect this pass.
      connectHandlers.slice().forEach((handler) => handler.run());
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
  connectHandlers = [];
}

/**
 * Registers `run` to fire immediately if the socket is already connected,
 * and again on every future (re)connect — including stompjs's automatic
 * reconnects (`reconnectDelay`). This keeps subscriptions and one-time
 * handshake messages (e.g. presence join) alive across a network blip,
 * instead of silently going dead after the first reconnect.
 *
 * Returns a function that de-registers `run` so it stops firing on future
 * connects — callers must invoke this on their own teardown (e.g. a
 * `subscribe()` consumer unmounting) or the registry leaks a growing list
 * of dead callbacks across repeated mount/unmount cycles on one long-lived
 * connection.
 */
export function onConnected(run: () => void): () => void {
  const handler: ConnectHandler = { id: nextHandlerId++, run };
  connectHandlers.push(handler);
  if (isConnected) run();

  return () => {
    connectHandlers = connectHandlers.filter((h) => h.id !== handler.id);
  };
}

export function subscribe(
  topic: string,
  cb: (msg: any) => void,
): () => void {
  let subscription: StompSubscription | null = null;

  const removeHandler = onConnected(() => {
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
    removeHandler();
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
