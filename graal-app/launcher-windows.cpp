#define WIN32_LEAN_AND_MEAN
#include <windows.h>
#include <string>
#include <vector>

/** Starts the bundled native application without a console and returns its exit status. */
int WINAPI wWinMain(HINSTANCE, HINSTANCE, PWSTR arguments, int) {
    std::vector<wchar_t> path(32768);
    DWORD length = GetModuleFileNameW(nullptr, path.data(), static_cast<DWORD>(path.size()));
    if (length == 0 || length >= path.size()) return ERROR_BAD_PATHNAME;
    std::wstring directory(path.data(), length);
    directory.resize(directory.find_last_of(L"\\/"));
    std::wstring app = directory + L"\\app";
    std::wstring executable = app + L"\\WeiSome-native.exe";
    std::wstring command = L"\"" + executable + L"\" \"-Djava.home=" + app + L"\" " + arguments;
    STARTUPINFOW startup{};
    startup.cb = sizeof(startup);
    PROCESS_INFORMATION process{};
    if (!CreateProcessW(executable.c_str(), command.data(), nullptr, nullptr, FALSE,
                        CREATE_NO_WINDOW, nullptr, app.c_str(), &startup, &process)) {
        DWORD error = GetLastError();
        MessageBoxW(nullptr, L"WeiSome could not start. Please reinstall the application.",
                    L"WeiSome", MB_OK | MB_ICONERROR);
        return static_cast<int>(error);
    }
    CloseHandle(process.hThread);
    WaitForSingleObject(process.hProcess, INFINITE);
    DWORD exitCode = ERROR_PROCESS_ABORTED;
    GetExitCodeProcess(process.hProcess, &exitCode);
    CloseHandle(process.hProcess);
    return static_cast<int>(exitCode);
}
