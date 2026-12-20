// Puente con la app (Kotlin). Escritorio: cefQuery de JCEF. Android: el objeto YgdAndroid que pone el WebView.
// Los mensajes son JSON con un campo "t" (tipo).

const handlers = {};

export function send(msg) {
  const json = JSON.stringify(msg);
  if (window.cefQuery) window.cefQuery({ request: json, onSuccess() {}, onFailure() {} });
  else if (window.YgdAndroid) window.YgdAndroid.post(json);
  else console.log('ygd ->', json);
}

export function on(type, fn) {
  handlers[type] = fn;
}

// La app llama a window.ygd.receive('{"t":"..."}').
window.ygd = {
  receive(json) {
    const msg = typeof json === 'string' ? JSON.parse(json) : json;
    handlers[msg.t]?.(msg);
  },
};
