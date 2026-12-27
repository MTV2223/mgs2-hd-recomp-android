// Host-side fixes for MGS2 (disc 1, mgs2.xex 0.0.0.4). The problems and guest addresses were
// documented by the MetalGearSolidHDiOS project; this is a separate implementation.
#include <algorithm>
#include <atomic>
#include <chrono>
#include <cstdio>
#include <cstdlib>
#include <mutex>
#include <thread>
#include <unordered_map>
#include <unordered_set>

#include <rex/ppc/hook.h>
#include <rex/ppc/midasm.h>

#include "generated/mgs2/mgs2_funcs.h"
#include "pause.h"

using namespace std::chrono_literals;
using Clock = std::chrono::steady_clock;

// Direct3D polls this check until the GPU catches up (nonzero: keep waiting). On the console the
// loop pauses the CPU; recompiled, it would burn a whole core. Yield briefly, then sleep.
REX_EXTERN(__imp__sub_8214A488);
REX_HOOK_RAW(sub_8214A488) {
  __imp__sub_8214A488(ctx, base);
  if (ctx.r3.u32 == 0) {
    return;
  }
  static thread_local Clock::time_point first, last;
  const auto now = Clock::now();
  if (now - last > 2ms) {
    first = now;
  }
  last = now;
  if (now - first < 1ms) {
    std::this_thread::yield();
  } else {
    std::this_thread::sleep_for(100us);
  }
}

// XAudio2's render callback. The console asks for a block every 5.33 ms. A host that asks for
// several at once laps the game's short sound ring, and codec speech then never finishes.
static std::mutex g_audio_lock;
static std::unordered_map<u32, Clock::time_point> g_audio_due;
static std::atomic<int> g_audio_running{0};
static thread_local bool t_in_audio = false;

REX_EXTERN(__imp__sub_82AEF3C8);
REX_HOOK_RAW(sub_82AEF3C8) {
  [[maybe_unused]] const u32 client = ctx.r3.u32;
  game_pause::Wait();
  Clock::time_point due;
  {
    std::lock_guard guard(g_audio_lock);
    auto& next = g_audio_due[ctx.r3.u32];
    next = std::max(next + 5ms, Clock::now() - 5ms);
    due = next;
  }
  std::this_thread::sleep_until(due);
  ++g_audio_running;
  t_in_audio = true;
  __imp__sub_82AEF3C8(ctx, base);
  t_in_audio = false;
#ifdef MGS2_AUDIO_DUMP  // the final mix: 256 frames of 6 big endian floats
  static FILE* dump = std::fopen(std::getenv("MGS2_AUDIO_DUMP"), "wb");
  std::fwrite(base + REX_LOAD_U32(client + 24), 4, 256 * 6, dump);
#endif
  --g_audio_running;
}

// Ends an audio client. The game expects no callback to be in flight afterwards, and clears the
// client's stop event (at +48) with a plain store that the host event never sees.
REX_EXTERN(__imp__KeResetEvent);
REX_EXTERN(__imp__sub_82AEF4D0);
REX_HOOK_RAW(sub_82AEF4D0) {
  const u32 stop_event = REX_LOAD_U32(ctx.r3.u32 + 48);
  __imp__sub_82AEF4D0(ctx, base);
  if (!t_in_audio) {
    const auto limit = Clock::now() + 1s;
    while (g_audio_running != 0 && Clock::now() < limit) {
      std::this_thread::sleep_for(100us);
    }
  }
  if (stop_event != 0) {
    const auto saved = ctx;
    ctx.r3.u64 = stop_event;
    __imp__KeResetEvent(ctx, base);
    ctx = saved;
  }
}

// The thread that decodes streamed sound polls without a pause. This step returns the bytes it
// decoded, or 0 when its four 64 KB buffers are full or the stream has ended. It then held a whole
// core. A rest of a millisecond is far shorter than one buffer lasts.
REX_EXTERN(__imp__sub_823A9BE8);
REX_HOOK_RAW(sub_823A9BE8) {
  __imp__sub_823A9BE8(ctx, base);
  if (ctx.r3.u32 == 0) {
    std::this_thread::sleep_for(1ms);
  }
}

// The same thread, while its stream is neither playing (2) nor ending (0).
REX_MIDASM_HOOK(StreamIdle, (u32 state)) {
  if (state != 0) {
    std::this_thread::sleep_for(1ms);
  }
}
REX_MIDASM_AT(StreamIdle, 0x823A9E88, before, r11);

// XAudio2 waits here for its worker threads. The console paused the core with db16cyc.
REX_MIDASM_HOOK(WaitForVoices, ()) {
  std::this_thread::yield();
}
REX_MIDASM_AT(WaitForVoices, 0x82AECD1C, before);

// The render thread waits here until fewer than two frames are queued for the GPU, by asking for
// the count over and over. That held a core whenever the GPU was the slower side.
REX_MIDASM_HOOK(WaitForFrame, (u32 queued)) {
  game_pause::Wait();
  if (queued >= 3) {
    std::this_thread::sleep_for(100us);
  }
}
REX_MIDASM_AT(WaitForFrame, 0x82840CBC, before, r10);

// A thread can be given a debug name before it has started, which races with the runtime naming it.
// Such a name is only for debuggers, so drop it.
static std::mutex g_thread_lock;
static std::unordered_set<u32> g_started_threads;

REX_EXTERN(__imp__sub_82169970);
REX_HOOK_RAW(sub_82169970) {  // thread entry
  const u32 thread = REX_LOAD_U32(ctx.r13.u32 + 0x100);
  {
    std::lock_guard guard(g_thread_lock);
    g_started_threads.insert(REX_LOAD_U32(thread + 0x14C));
  }
  __imp__sub_82169970(ctx, base);
}

REX_EXTERN(__imp__sub_82975FE0);
REX_HOOK_RAW(sub_82975FE0) {  // RaiseException
  constexpr u32 kSetThreadName = 0x406D1388;
  if (ctx.r3.u32 == kSetThreadName && ctx.r5.u32 == 4 && ctx.r6.u32 != 0 &&
      REX_LOAD_U32(ctx.r6.u32) == 0x1000) {
    const u32 target = REX_LOAD_U32(ctx.r6.u32 + 8);
    std::lock_guard guard(g_thread_lock);
    if (target != 0xFFFFFFFF && !g_started_threads.contains(target)) {
      return;
    }
  }
  __imp__sub_82975FE0(ctx, base);
}

// The music player reads the next command of a track without checking that the track has data.
// Report such a track as finished (1).
REX_EXTERN(__imp__sub_8240F2C8);
REX_HOOK_RAW(sub_8240F2C8) {
  if (REX_LOAD_U32(0x83D3D2C8) == 0) {
    ctx.r3.u64 = 1;
    return;
  }
  __imp__sub_8240F2C8(ctx, base);
}

// The game draws the scene twice, once for each half of the screen: 1280x720 with 2x antialiasing
// does not fit in the 10 MB of the console's EDRAM. Without antialiasing the whole screen takes just
// the space of one half (720 tiles for color, 720 for depth), and one pass draws it.
static bool SinglePass() {
  static const bool on = [] {
    const char* value = std::getenv("MGS2_SINGLE_PASS");
    return !value || *value != '0';
  }();
  return on;
}

// Direct3D's CreateSurface(width, height, format, samples, parameters).
REX_EXTERN(__imp__sub_821513D0);
REX_HOOK_RAW(sub_821513D0) {
  if (SinglePass() && ctx.r3.u32 == 640 && ctx.r4.u32 == 720 && ctx.r6.u32 == 1) {
    ctx.r3.u64 = 1280;
    ctx.r6.u64 = 0;
  }
  __imp__sub_821513D0(ctx, base);
}

// The game's start of tiled drawing. The display object has the tile count at 1152, followed by
// their rectangles (left, top, right, bottom). The resolves at the end read the same list.
REX_EXTERN(__imp__sub_82386F30);
REX_HOOK_RAW(sub_82386F30) {
  const u32 display = ctx.r3.u32;
  if (SinglePass() && REX_LOAD_U32(display + 1152) == 2 && REX_LOAD_U32(display + 1164) == 640 &&
      REX_LOAD_U32(display + 1172) == 640) {
    REX_STORE_U32(display + 1152, 1);
    REX_STORE_U32(display + 1164, 1280);
  }
  __imp__sub_82386F30(ctx, base);
}

// The game's depth resolve. It reads the two samples (flags 16 and 32) into two textures, of which
// the shaders take the minimum. In a single pass there is one sample.
REX_EXTERN(__imp__sub_82841618);
REX_HOOK_RAW(sub_82841618) {
  if (SinglePass() && ctx.r5.u32 == 32) {
    ctx.r5.u64 = 16;
  }
  __imp__sub_82841618(ctx, base);
}
