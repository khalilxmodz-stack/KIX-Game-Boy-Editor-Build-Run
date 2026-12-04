#include <jni.h>
#include <stdint.h>
#include <stdlib.h>
#include <string.h>
#include <stdio.h>
#include <setjmp.h>

#define PEANUT_GB_IS_LITTLE_ENDIAN 1
#define ENABLE_LCD 1
#define AUDIO_SAMPLE_RATE 44100
#define MINIGB_APU_AUDIO_FORMAT_S16SYS
#include "minigb_apu.h"

static struct minigb_apu_ctx g_apu;

uint8_t audio_read(uint16_t address) {
    return minigb_apu_audio_read(&g_apu, address);
}

void audio_write(uint16_t address, uint8_t value) {
    minigb_apu_audio_write(&g_apu, address, value);
}

#define ENABLE_SOUND 1
#include "peanut_gb.h"

#define GB_WIDTH 160
#define GB_HEIGHT 144
#define GB_FRAME_PIXELS (GB_WIDTH * GB_HEIGHT)
#define MAX_CART_RAM 0x20000

static struct gb_s g_gb;
static uint8_t *g_rom = NULL;
static size_t g_rom_size = 0;
static uint8_t *g_cart_ram = NULL;
static size_t g_cart_ram_size = 0;
static uint32_t g_framebuffer[GB_FRAME_PIXELS];
static uint8_t g_loaded = 0;
static uint8_t g_jump_active = 0;
static jmp_buf g_error_jump;
static char g_error_text[160] = "No emulator error";
static char g_game_title[32] = "Game Boy";

static const uint32_t g_palette[4] = {
    0xFFE0F8D0u,
    0xFF88C070u,
    0xFF346856u,
    0xFF081820u
};

static uint8_t gb_rom_read(struct gb_s *gb, const uint_fast32_t address) {
    (void)gb;
    if (g_rom == NULL || address >= g_rom_size) return 0xFF;
    return g_rom[address];
}

static uint8_t gb_cart_ram_read(struct gb_s *gb, const uint_fast32_t address) {
    (void)gb;
    if (g_cart_ram == NULL || address >= g_cart_ram_size) return 0xFF;
    return g_cart_ram[address];
}

static void gb_cart_ram_write(struct gb_s *gb, const uint_fast32_t address, const uint8_t value) {
    (void)gb;
    if (g_cart_ram != NULL && address < g_cart_ram_size) g_cart_ram[address] = value;
}

static void gb_frontend_error(struct gb_s *gb, const enum gb_error_e error, const uint16_t address) {
    (void)gb;
    snprintf(g_error_text, sizeof(g_error_text), "Emulation error %d at 0x%04X", (int)error, address);
    if (g_jump_active) longjmp(g_error_jump, 1);
    abort();
}

static void gb_draw_line(struct gb_s *gb, const uint8_t *pixels, const uint_fast8_t line) {
    (void)gb;
    if (line >= GB_HEIGHT || pixels == NULL) return;
    uint32_t *dst = &g_framebuffer[line * GB_WIDTH];
    for (int x = 0; x < GB_WIDTH; ++x) dst[x] = g_palette[pixels[x] & 0x03u];
}

JNIEXPORT jint JNICALL
Java_com_kix_gameboystudio_EmulatorActivity_nativeLoad(JNIEnv *env, jclass type, jbyteArray rom_array) {
    (void)type;
    if (rom_array == NULL) return -1;

    jsize length = (*env)->GetArrayLength(env, rom_array);
    if (length < 0x150 || length > 16 * 1024 * 1024) {
        snprintf(g_error_text, sizeof(g_error_text), "Invalid ROM size (%d bytes)", (int)length);
        return -1;
    }

    if (g_rom != NULL) free(g_rom);
    if (g_cart_ram != NULL) free(g_cart_ram);
    g_rom = (uint8_t *)malloc((size_t)length);
    g_cart_ram = (uint8_t *)calloc(1, MAX_CART_RAM);
    if (g_rom == NULL || g_cart_ram == NULL) {
        if (g_rom != NULL) free(g_rom);
        if (g_cart_ram != NULL) free(g_cart_ram);
        g_rom = NULL;
        g_cart_ram = NULL;
        snprintf(g_error_text, sizeof(g_error_text), "Not enough memory for this ROM");
        return -2;
    }

    (*env)->GetByteArrayRegion(env, rom_array, 0, length, (jbyte *)g_rom);
    if ((*env)->ExceptionCheck(env)) {
        (*env)->ExceptionClear(env);
        free(g_rom);
        free(g_cart_ram);
        g_rom = NULL;
        g_cart_ram = NULL;
        return -3;
    }

    g_rom_size = (size_t)length;
    g_cart_ram_size = MAX_CART_RAM;
    memset(&g_gb, 0, sizeof(g_gb));
    minigb_apu_audio_init(&g_apu);
    memset(g_framebuffer, 0xFF, sizeof(g_framebuffer));
    snprintf(g_error_text, sizeof(g_error_text), "No emulator error");

    enum gb_init_error_e init_result = gb_init(
        &g_gb, gb_rom_read, gb_cart_ram_read, gb_cart_ram_write,
        gb_frontend_error, NULL
    );

    if (init_result != GB_INIT_NO_ERROR) {
        snprintf(g_error_text, sizeof(g_error_text),
                 init_result == GB_INIT_INVALID_CHECKSUM
                    ? "ROM header checksum is invalid"
                    : "Unsupported Game Boy cartridge type");
        free(g_rom);
        free(g_cart_ram);
        g_rom = NULL;
        g_cart_ram = NULL;
        g_rom_size = 0;
        g_cart_ram_size = 0;
        g_loaded = 0;
        return (jint)init_result + 1;
    }

    size_t save_size = 0;
    if (gb_get_save_size_s(&g_gb, &save_size) == 0) {
        g_cart_ram_size = save_size > MAX_CART_RAM ? MAX_CART_RAM : save_size;
    } else {
        g_cart_ram_size = 0;
    }

    gb_init_lcd(&g_gb, gb_draw_line);
    gb_get_rom_name(&g_gb, g_game_title);
    if (g_game_title[0] == '\0') snprintf(g_game_title, sizeof(g_game_title), "Game Boy");
    g_loaded = 1;
    return 0;
}

JNIEXPORT jboolean JNICALL
Java_com_kix_gameboystudio_EmulatorActivity_nativeRunFrame(JNIEnv *env, jclass type, jintArray pixels, jshortArray audio_array) {
    (void)type;
    if (!g_loaded || pixels == NULL) return JNI_FALSE;

    if (setjmp(g_error_jump) != 0) {
        g_jump_active = 0;
        return JNI_FALSE;
    }

    g_jump_active = 1;
    gb_run_frame(&g_gb);
    g_jump_active = 0;

    (*env)->SetIntArrayRegion(env, pixels, 0, GB_FRAME_PIXELS, (const jint *)g_framebuffer);
    if ((*env)->ExceptionCheck(env)) return JNI_FALSE;

    if (audio_array != NULL && (*env)->GetArrayLength(env, audio_array) >= (jsize)AUDIO_SAMPLES_TOTAL) {
        audio_sample_t samples[AUDIO_SAMPLES_TOTAL];
        minigb_apu_audio_callback(&g_apu, samples);
        (*env)->SetShortArrayRegion(env, audio_array, 0, (jsize)AUDIO_SAMPLES_TOTAL, (const jshort *)samples);
    }
    return (*env)->ExceptionCheck(env) ? JNI_FALSE : JNI_TRUE;
}

JNIEXPORT void JNICALL
Java_com_kix_gameboystudio_EmulatorActivity_nativeSetJoypad(JNIEnv *env, jclass type, jint pressed) {
    (void)env;
    (void)type;
    if (g_loaded) g_gb.direct.joypad = (uint8_t)(~pressed);
}

JNIEXPORT void JNICALL
Java_com_kix_gameboystudio_EmulatorActivity_nativeReset(JNIEnv *env, jclass type) {
    (void)env;
    (void)type;
    if (g_loaded) {
        snprintf(g_error_text, sizeof(g_error_text), "No emulator error");
        gb_reset(&g_gb);
        minigb_apu_audio_init(&g_apu);
    }
}

JNIEXPORT jstring JNICALL
Java_com_kix_gameboystudio_EmulatorActivity_nativeTitle(JNIEnv *env, jclass type) {
    (void)type;
    return (*env)->NewStringUTF(env, g_game_title);
}

JNIEXPORT jstring JNICALL
Java_com_kix_gameboystudio_EmulatorActivity_nativeError(JNIEnv *env, jclass type) {
    (void)type;
    return (*env)->NewStringUTF(env, g_error_text);
}

JNIEXPORT jbyteArray JNICALL
Java_com_kix_gameboystudio_EmulatorActivity_nativeExportSave(JNIEnv *env, jclass type) {
    (void)type;
    if (!g_loaded || g_cart_ram_size == 0 || g_cart_ram == NULL) {
        return (*env)->NewByteArray(env, 0);
    }
    jbyteArray result = (*env)->NewByteArray(env, (jsize)g_cart_ram_size);
    if (result != NULL) {
        (*env)->SetByteArrayRegion(env, result, 0, (jsize)g_cart_ram_size, (const jbyte *)g_cart_ram);
    }
    return result;
}

JNIEXPORT void JNICALL
Java_com_kix_gameboystudio_EmulatorActivity_nativeImportSave(JNIEnv *env, jclass type, jbyteArray save_array) {
    (void)type;
    if (!g_loaded || g_cart_ram == NULL || save_array == NULL || g_cart_ram_size == 0) return;
    jsize length = (*env)->GetArrayLength(env, save_array);
    size_t copy_length = (size_t)length < g_cart_ram_size ? (size_t)length : g_cart_ram_size;
    (*env)->GetByteArrayRegion(env, save_array, 0, (jsize)copy_length, (jbyte *)g_cart_ram);
    if ((*env)->ExceptionCheck(env)) (*env)->ExceptionClear(env);
}

JNIEXPORT void JNICALL
Java_com_kix_gameboystudio_EmulatorActivity_nativeShutdown(JNIEnv *env, jclass type) {
    (void)env;
    (void)type;
    g_jump_active = 0;
    g_loaded = 0;
    if (g_rom != NULL) free(g_rom);
    if (g_cart_ram != NULL) free(g_cart_ram);
    g_rom = NULL;
    g_cart_ram = NULL;
    g_rom_size = 0;
    g_cart_ram_size = 0;
}
