#include <stddef.h>
struct Host;
struct Host *host_new(void);
char *host_eval(struct Host *h, const char *code, size_t len);
void host_free(struct Host *h);
