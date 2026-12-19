#ifndef GHOST_FFI_H
#define GHOST_FFI_H
#ifdef __cplusplus
extern "C" {
#endif
#include <stdint.h>
#include <stddef.h>
void ghost_apply_config(uint8_t enabled, uint8_t mode, uint8_t intensity, uint8_t intensity_lock, const char *manual_json);
void ghost_set_enabled(uint8_t enabled);
void ghost_set_intensity(uint8_t intensity);
void ghost_start_engine(void);
void ghost_stop_engine(void);
int32_t ghost_runtime_status(char *buf, size_t buflen);
#ifdef __cplusplus
}
#endif
#endif
