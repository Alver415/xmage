Mage.Gateway ${project.version}

XMage's client protocol over HTTP and server-sent events, for clients that can't use the Java client. Each gateway
session is an ordinary client session of an XMage server. It listens on 127.0.0.1:17180 by default.

Two ways to run it:

  Local     startGateway (no --server): starts the XMage server in the folder beside this one (../mage-server, as
            the XMage release lays them out) in the same Java process, then the gateway in front of it. Only this
            way does the gateway offer deck import, deck validation and card lookup, which need the server's card
            database. The server reads its own config/config.xml as always; stopping the gateway stops it.
            The server folder must come from the same XMage release as this gateway.

  Remote    startGateway --server host:port: the gateway alone, in front of a server that is already running,
            here or elsewhere. Deck import, validation and card lookup answer "library_unavailable".

Options:
  --bind address   address to listen on (default 127.0.0.1); any other address needs a token
  --port port      port to listen on (default 17180)
  --origin url     a web page origin that may call the gateway from a browser (CORS); repeatable

Set XMAGE_GATEWAY_TOKEN to require clients to send that bearer token. The server's usual Java system properties
(-Dxmage.testMode=true, -Dxmage.adminPassword=..., -Dxmage.config.path=...) work in local mode.
