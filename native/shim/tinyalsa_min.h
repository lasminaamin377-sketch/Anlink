#ifndef TINYALSA_MIN_H
#define TINYALSA_MIN_H
#if __has_include(<tinyalsa/asoundlib.h>)
#include <tinyalsa/asoundlib.h>
#else
#include <tinyalsa/pcm.h>
#include <tinyalsa/mixer.h>
#endif
#endif
