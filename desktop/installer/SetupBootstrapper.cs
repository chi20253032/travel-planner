using System;
using System.Diagnostics;
using System.IO;
using System.IO.Compression;
using System.Reflection;
using System.Text;
using System.Windows.Forms;

namespace FamilyTravelPlanner.Bootstrapper
{
    internal sealed class SliceStream : Stream
    {
        private readonly Stream _inner;
        private readonly long _start;
        private readonly long _length;
        private long _pos;

        public SliceStream(Stream inner, long start, long length)
        {
            _inner = inner;
            _start = start;
            _length = length;
            _inner.Position = start;
        }

        public override bool CanRead { get { return true; } }
        public override bool CanSeek { get { return true; } }
        public override bool CanWrite { get { return false; } }
        public override long Length { get { return _length; } }
        public override long Position
        {
            get { return _pos; }
            set { Seek(value, SeekOrigin.Begin); }
        }

        public override void Flush() {}
        public override void SetLength(long value) { throw new NotSupportedException(); }
        public override void Write(byte[] buffer, int offset, int count) { throw new NotSupportedException(); }

        public override long Seek(long offset, SeekOrigin origin)
        {
            long next;
            if (origin == SeekOrigin.Begin) next = offset;
            else if (origin == SeekOrigin.Current) next = _pos + offset;
            else next = _length + offset;
            if (next < 0 || next > _length) throw new ArgumentOutOfRangeException("offset");
            _pos = next;
            _inner.Position = _start + _pos;
            return _pos;
        }

        public override int Read(byte[] buffer, int offset, int count)
        {
            long remaining = _length - _pos;
            if (remaining <= 0) return 0;
            int toRead = (int)Math.Min(count, remaining);
            _inner.Position = _start + _pos;
            int n = _inner.Read(buffer, offset, toRead);
            _pos += n;
            return n;
        }
    }

    internal static class Program
    {
        private const string Magic = "FTPSFX61";

        [STAThread]
        private static int Main()
        {
            string tempRoot = Path.Combine(Path.GetTempPath(), "FTPSetup_" + Guid.NewGuid().ToString("N").Substring(0, 8));
            try
            {
                string exePath = Assembly.GetExecutingAssembly().Location;
                using (FileStream fs = new FileStream(exePath, FileMode.Open, FileAccess.Read, FileShare.Read))
                {
                    if (fs.Length < 16)
                    {
                        MessageBox.Show("Installer payload footer missing.", "Family Travel Planner Setup", MessageBoxButtons.OK, MessageBoxIcon.Error);
                        return 1;
                    }
                    fs.Seek(-16, SeekOrigin.End);
                    byte[] footer = new byte[16];
                    int read = fs.Read(footer, 0, 16);
                    string tag = Encoding.ASCII.GetString(footer, 8, 8);
                    long payloadLen = BitConverter.ToInt64(footer, 0);
                    long payloadStart = fs.Length - 16 - payloadLen;

                    if (read != 16 || tag != Magic || payloadLen <= 0 || payloadStart <= 0)
                    {
                        MessageBox.Show("Installer archive integrity check failed.", "Family Travel Planner Setup", MessageBoxButtons.OK, MessageBoxIcon.Error);
                        return 2;
                    }

                    Directory.CreateDirectory(tempRoot);
                    string normalizedRoot = Path.GetFullPath(tempRoot).TrimEnd(Path.DirectorySeparatorChar) + Path.DirectorySeparatorChar;
                    using (SliceStream slice = new SliceStream(fs, payloadStart, payloadLen))
                    using (ZipArchive zip = new ZipArchive(slice, ZipArchiveMode.Read))
                    {
                        foreach (ZipArchiveEntry entry in zip.Entries)
                        {
                            string destPath = Path.GetFullPath(Path.Combine(tempRoot, entry.FullName));
                            if (!destPath.StartsWith(normalizedRoot, StringComparison.OrdinalIgnoreCase))
                            {
                                throw new IOException("Blocked unsafe ZIP entry path: " + entry.FullName);
                            }
                            if (string.IsNullOrEmpty(entry.Name))
                            {
                                Directory.CreateDirectory(destPath);
                            }
                            else
                            {
                                string parent = Path.GetDirectoryName(destPath);
                                if (!string.IsNullOrEmpty(parent)) Directory.CreateDirectory(parent);
                                entry.ExtractToFile(destPath, true);
                            }
                        }
                    }
                }

                string appDir = Path.Combine(tempRoot, "FamilyTravelPlanner");
                string setupUiExe = Path.Combine(appDir, "FamilyTravelPlannerSetup.exe");
                if (!File.Exists(setupUiExe))
                {
                    MessageBox.Show("Custom Setup UI binary not found in archive.", "Family Travel Planner Setup", MessageBoxButtons.OK, MessageBoxIcon.Error);
                    return 3;
                }

                StringBuilder argsBuilder = new StringBuilder();
                argsBuilder.Append("--source-dir \"").Append(appDir).Append("\"");
                string[] rawArgs = Environment.GetCommandLineArgs();
                for (int i = 1; i < rawArgs.Length; i++)
                {
                    string a = rawArgs[i];
                    if (string.IsNullOrWhiteSpace(a)) continue;
                    argsBuilder.Append(" \"").Append(a.Replace("\"", "\\\"")).Append("\"");
                }

                ProcessStartInfo psi = new ProcessStartInfo
                {
                    FileName = setupUiExe,
                    Arguments = argsBuilder.ToString(),
                    WorkingDirectory = appDir,
                    UseShellExecute = false
                };
                using (Process proc = Process.Start(psi))
                {
                    if (proc != null)
                    {
                        proc.WaitForExit();
                        return proc.ExitCode;
                    }
                }
                return 0;
            }
            catch (Exception ex)
            {
                MessageBox.Show("Setup initialization failed:\n" + ex.Message, "Family Travel Planner Setup", MessageBoxButtons.OK, MessageBoxIcon.Error);
                return 4;
            }
            finally
            {
                for (int attempt = 0; attempt < 4; attempt++)
                {
                    try
                    {
                        if (Directory.Exists(tempRoot))
                        {
                            Directory.Delete(tempRoot, true);
                        }
                        break;
                    }
                    catch
                    {
                        System.Threading.Thread.Sleep(250);
                    }
                }
            }
        }
    }
}
