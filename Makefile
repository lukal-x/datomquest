.PHONY: server demo

server:
	npx shadow-cljs compile datom-server && node target/datom-server.js

demo:
	npx shadow-cljs watch demo
