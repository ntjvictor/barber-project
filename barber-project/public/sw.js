// "Ajudante em segundo plano" (service worker) do app instalável da barbearia.
// Fica no celular de quem instalou o app. Por enquanto só existe (o celular exige para instalar);
// na próxima etapa é ele que vai receber as notificações (lembrete do horário etc.).
// Ele NÃO guarda páginas: tudo continua vindo da internet, sempre atualizado.

self.addEventListener("install", () => self.skipWaiting());
self.addEventListener("activate", (event) => event.waitUntil(self.clients.claim()));

// Repassa tudo para a internet (sem guardar nada). Ter este "fetch" ajuda o celular a reconhecer o app.
self.addEventListener("fetch", () => {});
