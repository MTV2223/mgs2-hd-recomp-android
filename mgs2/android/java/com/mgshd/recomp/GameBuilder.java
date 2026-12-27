package com.mgshd.recomp;

import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Makes the game's library from the player's own disc. The app has no game code: it reads the
 * program from the disc, the recompiler (librexglue.so) turns it into C++, and Clang, which
 * is a part of Zig (libzig.so), into native code. Uses nothing of Android, so it can be tested on a PC.
 */
final class GameBuilder {
  /** The disc revision that the addresses in the manifest are for. */
  private static final String PROGRAM = "mgs2.xex",
      PROGRAM_SHA256 = "f0c87b56e5699a9a23fa69011afc0d1705735daa546c2f956e47f4163292aaec";

  interface Listener {
    /** @param done From 0 to 1. */
    void progress(String step, float done);
  }

  /** A failure whose message the player can act on. */
  static final class BuildException extends IOException {
    BuildException(String message) {
      super(message);
    }
  }

  private final File tools, work, log;
  private final int jobs;
  private final Listener listener;
  private final List<Process> running = Collections.synchronizedList(new ArrayList<>());
  private volatile boolean cancelled;

  /**
   * @param tools The folder with the native libraries and programs of the app.
   * @param work Gets several hundred MB of temporary files. A stopped build continues there.
   */
  GameBuilder(File tools, File work, File log, int jobs, Listener listener) {
    this.tools = tools;
    this.work = work;
    this.log = log;
    this.jobs = jobs;
    this.listener = listener;
  }

  void cancel() {
    cancelled = true;
    synchronized (running) {
      for (Process process : running) {
        process.destroyForcibly();
      }
    }
  }

  void build(FileChannel image, InputStream kit, File result) throws Exception {
    listener.progress("Checking your disc", 0);
    byte[] program = new Disc(image).file(PROGRAM);
    if (program == null) {
      throw new BuildException("There is no MGS2 on this disc. Choose disc 1 of the HD Collection.");
    }
    StringBuilder digest = new StringBuilder();
    for (byte part : MessageDigest.getInstance("SHA-256").digest(program)) {
      digest.append(String.format("%02x", part));
    }
    if (!digest.toString().equals(PROGRAM_SHA256)) {
      throw new BuildException("This disc has a different version of MGS2, or the image is damaged. "
          + "Supported: title 4B4E0840, media 34C740C3, version 0.0.0.4.");
    }

    File project = new File(work, "project/mgs2"), objects = new File(project, "obj");
    File ready = new File(work, "ready"), source = new File(project, "generated/mgs2");
    if (!ready.exists()) {
      listener.progress("Unpacking the tools", 0.01f);
      delete(work);
      unzip(kit, work);
      File input = new File(work, "project/input");
      if (!input.mkdirs() || !objects.mkdirs() || !new File(work, "tmp").mkdirs()) {
        throw new BuildException("There is no space left on the device.");
      }
      Files.write(new File(input, PROGRAM).toPath(), program);
      listener.progress("Translating the game", 0.02f);
      run(project, Arrays.asList(tool("librexglue.so"), "--log-file", work + "/recompiler.log",
          "codegen", "mgs2_manifest.toml", "--threads", String.valueOf(jobs)));
      compile(project, "-fpch-instantiate-templates", "-x", "c++-header",
          "generated/mgs2/mgs2_pch.h", "-o", "obj/pch.pch");
      Files.write(ready.toPath(), new byte[0]);
    }

    // Nothing calls the functions of *_register.cpp. The largest files first, so that no core is
    // left with one of them at the end.
    File[] files = source.listFiles(
        (folder, name) -> name.endsWith(".cpp") && !name.endsWith("_register.cpp"));
    if (files == null || files.length == 0) {
      delete(work);
      throw new BuildException("The game was not translated. Try again.");
    }
    Arrays.sort(files, (a, b) -> Long.compare(b.length(), a.length()));
    long all = 0;
    for (File file : files) {
      all += file.length();
    }
    final long total = all;
    final long[] done = {0};
    List<String> names = new ArrayList<>();
    ExecutorService pool = Executors.newFixedThreadPool(jobs);
    try {
      List<Future<?>> results = new ArrayList<>();
      for (File file : files) {
        String name = file.getName().replace(".cpp", "");
        names.add("obj/" + name + ".o");
        results.add(pool.submit(() -> {
          File object = new File(objects, name + ".o"), part = new File(objects, name + ".part");
          if (!object.exists()) {
            compile(project, "-include-pch", "obj/pch.pch", "-c", "generated/mgs2/" + name + ".cpp",
                "-o", "obj/" + name + ".part");
            if (!part.renameTo(object)) {
              throw new BuildException("There is no space left on the device.");
            }
          }
          synchronized (done) {
            done[0] += file.length();
            listener.progress("Building the game", 0.06f + 0.91f * done[0] / total);
          }
          return null;
        }));
      }
      for (Future<?> one : results) {
        try {
          one.get();
        } catch (java.util.concurrent.ExecutionException e) {
          cancel();
          throw e.getCause() instanceof Exception ? (Exception) e.getCause() : e;
        }
      }
    } finally {
      pool.shutdownNow();
    }

    listener.progress("Putting it together", 0.97f);
    link(project, names);
    File folder = result.getParentFile();
    if (!folder.isDirectory() && !folder.mkdirs()) {
      throw new BuildException("There is no space left on the device.");
    }
    Files.move(new File(project, "libmgs2.so").toPath(), result.toPath(),
        StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    delete(work);
    listener.progress("Ready", 1);
  }

  private String tool(String name) {
    return new File(tools, name).getPath();
  }

  private void compile(File project, String... rest) throws IOException, InterruptedException {
    String kit = work.getPath();
    List<String> command = new ArrayList<>(Arrays.asList(tool("libzig.so"), "clang", "--driver-mode=g++",
        "--target=aarch64-none-linux-android33", "-nostdinc", "-nostdinc++",
        "-isystem", kit + "/include/sys/c++/v1", "-isystem", kit + "/clang/include",
        "-isystem", kit + "/include/sys/aarch64-linux-android", "-isystem", kit + "/include/sys",
        "-DANDROID", "-DREX_PHYSICAL_OFFSET_IN_CODE=0", "-DCMAKE_INTDIR=\"Release\"",
        "-DIMGUI_USER_CONFIG=\"rex/ui/imgui_config.h\"", "-I.", "-Isrc", "-Igenerated/mgs2",
        "-isystem", kit + "/include/sdk", "-fdata-sections", "-ffunction-sections",
        "-funwind-tables", "-fasynchronous-unwind-tables", "-fno-stack-protector",
        "-D_FORTIFY_SOURCE=2", "-O3", "-DNDEBUG", "-std=gnu++23", "-fPIC", "-march=armv8.2-a",
        "-g0"));
    command.addAll(Arrays.asList(rest));
    run(project, command);
  }

  private void link(File project, List<String> names) throws IOException, InterruptedException {
    String system = work + "/lib/sys/";
    List<String> arguments = new ArrayList<>(Arrays.asList("-EL", "-m", "aarch64linux", "-shared",
        "-z", "now", "-z", "relro", "-z", "max-page-size=16384", "--hash-style=gnu",
        "--eh-frame-hdr", "--enable-new-dtags", "--gc-sections", "-Bsymbolic-functions",
        "--no-undefined", "--build-id=sha1", "-s", "-soname", "libmgs2.so", "-o", "libmgs2.so",
        system + "crtbegin_so.o"));
    arguments.addAll(names);
    for (String line : Files.readAllLines(new File(work, "link.txt").toPath())) {
      if (line.startsWith("SO:")) {
        arguments.add(tool(line.substring(3)));
      } else if (line.startsWith("lib/")) {
        arguments.add(work + "/" + line);
      }
    }
    arguments.add(tool("libc++_shared.so"));
    for (String name : new String[] {"libandroid.so", "liblog.so", "libdl.so", "libm.so",
        "libbuiltins.a", "libunwind.a", "libc.so", "libbuiltins.a", "crtend_so.o"}) {
      arguments.add(system + name);
    }
    StringBuilder response = new StringBuilder();
    for (String argument : arguments) {
      response.append('"').append(argument).append("\"\n");
    }
    Files.write(new File(project, "link.rsp").toPath(),
        response.toString().getBytes(StandardCharsets.UTF_8));
    run(project, Arrays.asList(tool("libzig.so"), "ld.lld", "@link.rsp"));
  }

  private void run(File folder, List<String> command) throws IOException, InterruptedException {
    if (cancelled) {
      throw new InterruptedException();
    }
    ProcessBuilder builder = new ProcessBuilder(command).directory(folder).redirectErrorStream(true);
    builder.environment().put("LD_LIBRARY_PATH", tools.getPath());
    builder.environment().put("TMPDIR", work + "/tmp");
    builder.environment().put("HOME", work.getPath());
    Process process = builder.start();
    running.add(process);
    if (cancelled) {
      process.destroyForcibly();
    }
    process.getOutputStream().close();
    byte[] tail = new byte[0];
    try (InputStream output = process.getInputStream()) {
      byte[] buffer = new byte[1 << 13];
      for (int n; (n = output.read(buffer)) > 0; ) {
        int keep = Math.min(tail.length, Math.max(0, (1 << 14) - n));
        byte[] next = new byte[keep + n];
        System.arraycopy(tail, tail.length - keep, next, 0, keep);
        System.arraycopy(buffer, 0, next, keep, n);
        tail = next;
      }
    }
    int code = process.waitFor();
    running.remove(process);
    if (cancelled) {
      throw new InterruptedException();
    }
    if (code != 0) {
      synchronized (this) {
        try (OutputStream out = new FileOutputStream(log, true)) {
          out.write((String.join(" ", command) + "\nended with " + code + "\n")
              .getBytes(StandardCharsets.UTF_8));
          out.write(tail);
          out.write('\n');
        }
      }
      boolean killed = code == 137 || code == 9;
      throw new BuildException(killed
          ? "Android stopped the build, probably to free memory. Close other apps and try again."
          : "The build failed (" + new File(command.get(0)).getName() + ", " + code
              + "). Share the logs so it can be fixed.");
    }
  }

  private void unzip(InputStream raw, File target) throws IOException {
    byte[] buffer = new byte[1 << 16];
    String root = target.getCanonicalPath() + File.separator;
    try (ZipInputStream in = new ZipInputStream(raw)) {
      for (ZipEntry entry; (entry = in.getNextEntry()) != null; ) {
        File file = new File(target, entry.getName());
        if (!file.getCanonicalPath().startsWith(root)) {
          throw new IOException("bad entry " + entry.getName());
        }
        if (entry.isDirectory()) {
          continue;
        }
        file.getParentFile().mkdirs();
        try (OutputStream out = new BufferedOutputStream(new FileOutputStream(file))) {
          for (int n; (n = in.read(buffer)) > 0; ) {
            out.write(buffer, 0, n);
          }
        }
      }
    }
  }

  static void delete(File file) {
    File[] files = file.listFiles();
    if (files != null) {
      for (File inside : files) {
        delete(inside);
      }
    }
    file.delete();
  }
}
