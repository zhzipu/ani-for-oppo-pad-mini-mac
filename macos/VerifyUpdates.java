// SPDX-License-Identifier: AGPL-3.0-only
import me.him188.ani.app.desktop.MacUpdates;
import me.him188.ani.app.platform.AniBuildConfigDesktop;

class VerifyUpdates {
    public static void main(String[] args) {
        String current = AniBuildConfigDesktop.INSTANCE.getVersionName();
        if (!current.equals(args[0])) throw new AssertionError(current);
        String json = """
            [{"tag_name":"v7.0.0","draft":false,"prerelease":false,"assets":[
             {"browser_download_url":"https://github.com/zhzipu/ani-for-oppo-pad-mini-mac/releases/download/v7.0.0/ani-macos-aarch64.zip"}]}]
            """;
        if (!MacUpdates.select(json,"6.5.2").getName().equals("7.0.0")
                || MacUpdates.select(json,"7.0.1") != null
                || MacUpdates.select(json.replace("aarch64","x86_64"),"6.5.2") != null
                || MacUpdates.select(json.replace("zhzipu","other"),"6.5.2") != null
                || MacUpdates.select("[]",current) != null) throw new AssertionError();
        System.out.println("Mac version and GitHub releases verified: " + current);
    }
}
