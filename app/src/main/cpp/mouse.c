#include <fcntl.h>
#include <jni.h>
#include <linux/input.h>
#include <poll.h>
#include <stdio.h>
#include <sys/ioctl.h>
#include <unistd.h>

#define BITS (8 * sizeof(long))
#define TEM(vetor, n) ((vetor[(n) / BITS] >> ((n) % BITS)) & 1)

/* Procura o primeiro mouse e pega ele só para o app. Devolve -1 se não achar. */
JNIEXPORT jint JNICALL
Java_com_taylon_mapeador_Injetor_pegarMouse(JNIEnv *env, jclass c) {
    char caminho[64];
    for (int i = 0; i < 64; i++) {
        snprintf(caminho, sizeof(caminho), "/dev/input/event%d", i);
        int fd = open(caminho, O_RDONLY | O_NONBLOCK);
        if (fd < 0) continue;
        unsigned long rel[REL_MAX / BITS + 1] = {0};
        unsigned long key[KEY_MAX / BITS + 1] = {0};
        ioctl(fd, EVIOCGBIT(EV_REL, sizeof(rel)), rel);
        ioctl(fd, EVIOCGBIT(EV_KEY, sizeof(key)), key);
        if (TEM(rel, REL_X) && TEM(rel, REL_Y) && TEM(key, BTN_LEFT)
                && ioctl(fd, EVIOCGRAB, 1) == 0) {
            return fd;
        }
        close(fd);
    }
    return -1;
}

/* Lê um evento. 1 = leu, 0 = nada ainda, -1 = mouse desconectado. */
JNIEXPORT jint JNICALL
Java_com_taylon_mapeador_Injetor_lerMouse(JNIEnv *env, jclass c, jint fd, jintArray saida, jint espera) {
    struct input_event ev;
    if (read(fd, &ev, sizeof(ev)) != sizeof(ev)) {
        struct pollfd p = {fd, POLLIN, 0};
        if (poll(&p, 1, espera) > 0 && (p.revents & (POLLERR | POLLHUP))) return -1;
        if (read(fd, &ev, sizeof(ev)) != sizeof(ev)) return 0;
    }
    jint dados[3] = {ev.type, ev.code, ev.value};
    (*env)->SetIntArrayRegion(env, saida, 0, 3, dados);
    return 1;
}

JNIEXPORT void JNICALL
Java_com_taylon_mapeador_Injetor_largarMouse(JNIEnv *env, jclass c, jint fd) {
    ioctl(fd, EVIOCGRAB, 0);
    close(fd);
}
