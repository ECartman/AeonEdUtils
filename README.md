# AeonEdUtils

**AeonEdUtils** is a Java library with shared classes for desktop applications: it watches the clipboard, handles drag and drop, writes log files, reads links, and has helpers for errors, bytes and threads.

| | |
|---|---|
| **Language** | Java 21 or later |
| **Build tool** | Maven |
| **Version** | 1.13 |
| **Dependencies** | None, only the JDK (JUnit for the tests) |
| **Java module** | `com.aeongames.edi.utils` |
| **License** | MPL-2.0 |

## Contents

- [Build](#build)
- [Use it in a project](#use-it-in-a-project)
- [What is inside](#what-is-inside)
- [Examples](#examples)
- [Good to know](#good-to-know)
- [Changes in 1.13](#changes-in-113)
- [Contributing](#contributing)
- [License](#license)

## Build

You need JDK 21 or later, and Maven.

```
git clone https://github.com/ECartman/AeonEdUtils.git
cd AeonEdUtils
mvn install
```

This runs the tests, creates the jar in the `target` folder, and adds the library to your local Maven repository. The library is not on Maven Central, so you need this step before you use it.

## Use it in a project

Add this to the `pom.xml` of your project:

```xml
<dependency>
    <groupId>com.aeongames.edi.utils</groupId>
    <artifactId>AeonEdUtils</artifactId>
    <version>1.13</version>
</dependency>
```

If your project has a `module-info.java`, also add this line to it:

```
requires com.aeongames.edi.utils;
```

It works on Windows, macOS and Linux. The clipboard and drag and drop need a screen, and can behave differently on each system.

## What is inside

```
com.aeongames.edi.utils
├── common           Bytes, character sets, data sizes
├── datatransfer     Handlers for data from the clipboard or a drop
│   ├── clipboard    Watch the clipboard
│   └── dnd          Drag and drop
├── error            Logging and error details
├── threading        Wait for a signal, ask a task to stop
└── web              Read the data of a link
```

### `datatransfer`

| Class | What it does |
|---|---|
| `clipboard.ClipboardService` | Watches the system clipboard in its own thread, and calls your code when it changes |
| `dnd.DragAndDropHelper` | Receives the data that the user drops on a component |
| `dnd.DragDropEventListener` | Tells you when a drag enters or leaves, and when a drop ends, so you can update the window |
| `FlavorProcessor` | The code that you write to handle the data. The same one works for the clipboard and for a drop |
| `FlavorHandler` | Joins a `FlavorProcessor` with the types of data that it accepts |
| `DataTransferException` | Throw it if the data cannot be read. The clipboard service tries again, up to 3 times |

### `error`

| Class | What it does |
|---|---|
| `LoggingHelper` | Gives each class a logger that also writes to a file in the `Logs` folder |
| `ErrorData` | Holds a title, a message and the stack trace of an error, ready to show to the user |

### `common`

| Class | What it does |
|---|---|
| `ByteUtils` | Converts bytes to hexadecimal text and back, reverses them, and puts values in a `ByteBuffer` |
| `DataSizes` | Data sizes from bytes to exabytes, in decimal and binary values |
| `SkipInputStream` | Reads UTF-16 or UTF-32 text as one byte for each character. Useful for Base64 text |
| `CharsetCompatibilityChecker` | Tells if a character set works with ASCII or Base64 |

### `threading`

| Class | What it does |
|---|---|
| `SignalWaiter` | Makes threads wait until another thread gives the signal |
| `StopSignalProvider` | Tells a long task that it must stop |

### `web`

| Class | What it does |
|---|---|
| `LinkReader` | Reads the data of a link into memory. If the server sends the size and something is missing, it is an error |
| `ProgressListener` | Gets the progress of `LinkReader`, and how it ended |
| `DownloadResult` | Tells if a download was completed, failed or was cancelled, and its error |

## Examples

### Watch the clipboard

Add your handlers before you start the service:

```java
ClipboardService service = ClipboardService.getClipboardService();

service.addFlavorHandler((flavor, stop, data) -> {
    try {
        String text = (String) data.getTransferData(flavor);
        System.out.println("Copied: " + text);
        return true; // handled, do not call the other handlers
    } catch (UnsupportedFlavorException | IOException ex) {
        throw new DataTransferException(ex); // try again
    }
}, DataFlavor.stringFlavor);

service.StartClipBoardService();
// ... and when you do not need it anymore
service.StopClipBoardService();
```

This is what happens when the user copies something:

```
The clipboard changes
   ↓
ClipboardService calls the first handler that accepts the data
   ↓
true  → done
false → calls the next handler
error → tries again, up to 3 times
```

Use `addPriorityFlavorHandler` to put a handler first. For big data, check `stop.isStopSignalReceived()` while you read, and return if it is `true`.

### Receive files with drag and drop

```java
DragAndDropHelper helper = new DragAndDropHelper();

helper.addFlavorHandler((flavor, stop, data) -> {
    try {
        List<?> files = (List<?>) data.getTransferData(flavor);
        files.forEach(file -> System.out.println("Dropped: " + file));
        return true;
    } catch (UnsupportedFlavorException | IOException ex) {
        throw new DataTransferException(ex);
    }
}, DataFlavor.javaFileListFlavor);

helper.RegisterTarget(panel); // any Swing or AWT component
```

### Write a log file

```java
Logger logger = LoggingHelper.getClassLoggerForMe();
logger.info("The application started");
```

The file is in the `Logs` folder, with the name of your class: `Logs/com.example.Main.0.log`.

### Show an error

```java
try {
    Integer.parseInt("abc");
} catch (NumberFormatException ex) {
    ErrorData error = new ErrorData("Wrong number", "Please write a number", ex);
    System.out.println(error.getErrorTitle() + ": " + error.getErrorMessage());
    System.out.println(error.getErrorStack());
}
```

### Bytes and sizes

```java
String hex = ByteUtils.byteArrayToString(new byte[]{10, -1}); // "0aff"
byte[] bytes = ByteUtils.hexToBytes(hex);                     // {10, -1}

long binary = 5 * DataSizes.Megabyte.size();           // 5242880
long decimal = 5 * DataSizes.Megabyte.getNumericSize(); // 5000000
```

### Decode Base64 text in UTF-16

`getWrappedStream` decodes the text and calculates its digest at the same time:

```java
MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
try (var in = SkipInputStream.getWrappedStream(source, StandardCharsets.UTF_16LE, sha256)) {
    byte[] decoded = in.readAllBytes();
    String digest = ByteUtils.byteArrayToString(sha256.digest());
}
```

### Read a link

```java
byte[] data = new LinkReader("MyProgram").read(URI.create("https://example.com/photo.png").toURL());
```

To show the progress and how the download ended, add a listener. `total` is -1 if the server does not send the size:

```java
byte[] data = new LinkReader("MyProgram").read(link, new ProgressListener() {
    @Override
    public void progress(long downloaded, long total) {
        System.out.println(downloaded + " of " + total);
    }

    @Override
    public void finished(DownloadResult result) {
        switch (result.getStatus()) {
            case COMPLETED -> System.out.println("Done");
            case CANCELLED -> System.out.println("Cancelled");
            case FAILED -> System.out.println("Error: " + result.getError().getMessage());
        }
    }
});
```

To cancel it, interrupt the thread that called `read`. For example, `cancel(true)` of a `SwingWorker` does it. Then `read` throws a `ClosedByInterruptException`, and the connection closes.

### Wait for a signal

```java
SignalWaiter waiter = new SignalWaiter();
waiter.StartWaitSignal(); // without this, waitForSignal() does not wait

new Thread(() -> {
    System.out.println("Working");
    waiter.Signal();
}).start();

waiter.waitForSignal();
System.out.println("Done");
```

## Good to know

**Clipboard**
- Your handlers run in the thread of the service. To change a Swing window from a handler, use `SwingUtilities.invokeLater`.
- You cannot add or remove handlers while the service is running.
- After each change, the service puts the same data back on the clipboard, to become its owner. Java needs this to notice the next change. With a lot of data (about 40 MB or more) this can be slow.
- The thread of the service does not keep your program open.
- Without a screen, `getClipboardService()` throws a `HeadlessException`.

**Drag and drop**
- Your handlers normally run in the Swing thread. Do long work in another thread, or the window stops responding.

**Links**
- `LinkReader` waits for the network. Do not call it from the Swing thread, or the window stops responding.
- It waits up to 15 seconds for the server, and reads up to 256 MB. Use the other constructor to change this.
- Some servers do not send the size, and only close the connection at the end. If it closes too early, `LinkReader` cannot notice it. Check the data if it must be complete.
- It follows redirections, also from http to https, but never from https to http.
- `progress` runs in the thread of the download, not in the one that called `read`, and not in the Swing thread. It must be quick, because the download waits for it.
- `finished` is called only once, and there is no progress after it. It runs in the thread that called `read`, before it returns or throws.

**Logs**
- The `Logs` folder is created in the folder where the program runs.
- Each logger can use up to 5 files of 512 MB. Then the oldest one is replaced.
- `LoggingHelper` sets the level of its loggers to `ALL`. Change it with `logger.setLevel(...)`.

## Changes in 1.13

Some names had a mistake. The old ones still work, but they are deprecated:

| Old | New |
|---|---|
| `ErrorData.getErrorTittle()` | `getErrorTitle()` |
| `DataTransferException.getUnderlineEx()` | `getUnderlyingException()` |
| `DataSizes.bytee` | `DataSizes.Byte` |

- `DataSizes.bytee.name()` returns `Byte` now, and `DataSizes.valueOf("bytee")` does not work anymore. A `switch` must use `Byte`.
- The documentation is corrected and complete, and the messages of the log and of the errors are clearer.

## Contributing

Pull requests are welcome. For major changes, please open an issue first to discuss what you would like to change.

Please update the tests too, and run them with `mvn test`. They do not need a screen, and do not change your clipboard.

## License

Copyright © 2012-2026 Eduardo Vindas Cordoba.

This library is under the [Mozilla Public License 2.0](LICENSE). In short: you can use it in any program, also in closed and commercial ones. If you distribute changed versions of these files, you must share the source code of those files under the same license.

Copies published before this license change are under the GPL-2.0.
