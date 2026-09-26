import "@testing-library/jest-dom/vitest";

// Polyfill document.execCommand for jsdom (it's not implemented by default)
if (typeof document.execCommand !== "function") {
  Object.defineProperty(document, "execCommand", {
    value: function () {
      return true;
    },
    writable: true,
    configurable: true,
  });
}
