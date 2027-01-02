plugins {
    id("me.modmuss50.mod-publish-plugin") version "2.2.1" apply false
    id("co.uzzu.dotenv.gradle") version "4.0.0"
}

stonecutter active "1.21.11-fabric"

// See https://stonecutter.kikugie.dev/wiki/config/params
stonecutter parameters {
    swaps["mod_version"] = "\"${properties["mod.version"]}\";"
    swaps["minecraft"] = "\"${current.version}\";"
    constants["fabric"] = current.project.endsWith("-fabric")
    constants["forge"] = current.project.endsWith("-forge")
    constants["neoforge"] = current.project.endsWith("-neoforge")
}

stonecutter tasks {
    order("publishModrinth")
}
