import "@testing-library/jest-dom";

Object.defineProperty(window, "matchMedia", {
  writable: true,
  value: (query: string) => ({
    matches: false,
    media: query,
    onchange: null,
    addListener: () => {},
    removeListener: () => {},
    addEventListener: () => {},
    removeEventListener: () => {},
    dispatchEvent: () => {},
  }),
});

if (typeof window.URL.createObjectURL === "undefined") {
  window.URL.createObjectURL = (blob: Blob) => `blob:http://localhost/${Math.random().toString(36).substring(7)}`;
}

if (typeof window.URL.revokeObjectURL === "undefined") {
  window.URL.revokeObjectURL = () => {};
}

