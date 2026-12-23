/* XIM end to end: a CUI X11 app with a text field, and jolt-xim (a real XIM
 * server) committing a fixed string when the field's input context gains
 * focus. The field's buffer must end up holding the committed text, which
 * proves CUI's X11 XIM client path delivers composed text into the UI.
 *
 * Run under xvfb-run; jolt-xim is located via JOLT_XIM (a path or bare name). */
#include <X11/Xlib.h>
#include <X11/keysym.h>
#include <cui/cui_app.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <unistd.h>
#include <signal.h>

static int failures;
static void expect(bool ok, const char *what) {
    printf("%s: %s\n", ok ? "ok" : "fail", what);
    if (!ok) failures++;
}

int main(void) {
    if (!getenv("DISPLAY")) return 77;
    const char *xim = getenv("JOLT_XIM");
    if (!xim) { printf("skip: set JOLT_XIM to the jolt-xim binary\n"); return 77; }

    pid_t srv = fork();
    if (srv == 0) {
        execl(xim, "jolt-xim", "--display", getenv("DISPLAY"), "--commit", "xyz", (char *)NULL);
        _exit(127);
    }
    usleep(900 * 1000);

    cui_app_desc desc = { .title = "XIM", .renderer = CUI_RENDERER_SOFTWARE };
    cui_app *app = cui_app_create(&desc);
    expect(app != NULL, "create the app");
    if (!app) return 1;
    cui_ctx *ui = cui_app_ui(app);

    static char buf[64];
    memset(buf, 0, sizeof buf);
    cui_begin_frame(ui, 0.016f);
    cui_input(ui, "field", buf, sizeof buf);
    cui_end_frame(ui);

    Display *dpy = XOpenDisplay(NULL);
    Window win = (Window)(uintptr_t)cui_app_native_window(app);
    /* the real path: give the window X input focus, which raises FocusIn, which
     * is what makes CUI XSetICFocus and jolt-xim commit on focus. A synthetic
     * KeyPress alone never produces FocusIn. */
    XMapWindow(dpy, win);
    XSync(dpy, False);
    XSetInputFocus(dpy, win, RevertToParent, CurrentTime);
    XSync(dpy, False);
    XEvent ev = { 0 };
    ev.xkey.type = KeyPress; ev.xkey.display = dpy;
    ev.xkey.window = win;
    ev.xkey.root = DefaultRootWindow(dpy);
    ev.xkey.keycode = XKeysymToKeycode(dpy, XK_Tab); ev.xkey.state = 0; ev.xkey.same_screen = True;
    XSendEvent(dpy, ev.xkey.window, False, NoEventMask, &ev);
    XSync(dpy, False);

    /* drive the loop: each cui_app_frame waits for the next X event, so the Tab
     * and the XIM commit that follows it wake it; cap the iterations. */
    for (int i = 0; i < 40 && !strstr(buf, "xyz"); i++) {
        /* drain the XIM commit: CUI reads the input context only on a key
         * event, so send a modifier press (no text) each frame. */
        XEvent drain = { 0 };
        drain.xkey.type = KeyPress; drain.xkey.display = dpy; drain.xkey.window = win;
        drain.xkey.root = DefaultRootWindow(dpy);
        drain.xkey.keycode = XKeysymToKeycode(dpy, XK_Shift_L); drain.xkey.state = 0; drain.xkey.same_screen = True;
        XSendEvent(dpy, win, False, NoEventMask, &drain);
        XSync(dpy, False);
        cui_app_wake(app);
        cui_app_frame(app);
        usleep(20 * 1000);
    }
    expect(strstr(buf, "xyz") != NULL, "the XIM commit lands in the field");
    printf("buffer='%s'\n", buf);

    kill(srv, 15);
    XCloseDisplay(dpy);
    return failures ? 1 : 0;
}
