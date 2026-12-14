# Shared by every proxied location in nginx.conf.template.
# Keep the browser's Host (with port), so anything Spring builds from it points back
# at nginx; pass the client's address and scheme along for logs.
proxy_set_header Host $http_host;
proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
proxy_set_header X-Forwarded-Proto $scheme;
