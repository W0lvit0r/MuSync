import { Client, StompSubscription } from "@stomp/stompjs";
import { SERVER_URL_WS } from "@/config";
import { loadAuthData } from "@/utils/storage";

interface ConnectHandler {
  id: number;
  run: () => void;
}

let client: Client | null = null;
let nextHandlerId = 0;
let connectHandlers: ConnectHandler[] = [];

/**
 * Connection readiness is read straight off the STOMP client instead of being
 * mirrored in a module-level boolean: stompjs only calls `onDisconnect` on a
 * *graceful* DISCONNECT receipt, so an ungraceful loss (backend restart,
 * network blip, laptop sleep) would leave a hand-tracked flag stuck at `true`
 * for the whole outage — and `Client.subscribe()` throws synchronously when
 * there is no live connection, which inside a React effect blanks the window.
 */
function isConnected(): boolean {
  return client?.connected === true;
}

export function connect(campaignId: number) {
  if (client && client.active) {
    console.warn("⚠️ Campaign socket already connected.");
    return;
  }

  // `disconnect()` drops the reference without awaiting the asynchronous
  // `deactivate()`, so a superseded client's lifecycle callbacks can still fire
  // after a newer client took over (campaign-id change, StrictMode double
  // mount). Capture this instance's identity and make every callback a no-op
  // once it is no longer the current client.
  const thisClient: Client = new Client({
    webSocketFactory: () => new WebSocket(`${SERVER_URL_WS}/ws`),
    // The server only accepts a STOMP CONNECT that carries the user's JWT.
    // Read it before every (re)connect, so a reconnect after the token was
    // renewed by a fresh login uses the current one.
    beforeConnect: async () => {
      const auth = await loadAuthData();
      thisClient.connectHeaders = auth?.jwt
        ? { Authorization: `Bearer ${auth.jwt}` }
        : {};
    },
    reconnectDelay: 5000,
    // stompjs logs every outgoing frame, CONNECT included: keep the token out of the console.
    debug: (msg) =>
      console.log(msg.replace(/(Authorization:Bearer )\S+/g, "$1<redacted>")),
    onConnect: () => {
      if (client !== thisClient) return;
      console.log(`✅ Campaign socket connected (campaign ${campaignId}).`);
      // Snapshot before running: a handler's own side effects may register
      // (or remove) another handler, which must not affect this pass.
      connectHandlers.slice().forEach((handler) => handler.run());
    },
    onStompError: (frame) => {
      if (client !== thisClient) return;
      console.error("❌ STOMP error:", frame);
    },
    onDisconnect: () => {
      if (client !== thisClient) return;
      console.log("🔌 Campaign socket disconnected.");
    },
    onWebSocketClose: () => {
      if (client !== thisClient) return;
      console.log("🔌 Campaign socket closed (ungraceful or reconnecting).");
    },
  });

  client = thisClient;
  client.activate();
}

export function disconnect() {
  if (client && client.active) {
    client.deactivate();
    console.log("🔌 Deactivated campaign socket.");
  }
  client = null;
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
  if (isConnected()) run();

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
