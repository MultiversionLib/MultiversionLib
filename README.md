MultiversionLib is a tool for mods that struggle supporting many mc versions at once with git branches for each.
With this - you can have just one branch.

The project is still in very early development stage and currently is made for usage within Visor project and its addons only.

## Multiversion Gradle
It is a Gradle plugin for both settings.gradle and build.gradle (+ stonecutter.gradle)
Has many helpful tools to automate building process for multiversioning.
Works together with stonecutter.

## Multiversion mod library (IN DEVELOPMENT)
It is a Minecraft mod that contains cross-version API

Mutiversion mod API does not intent to cover everything.

Instead, it is intended to cover major and commonly used parts of minecraft.

The rest is for your project to make.
Create your own multiversion package if multiversionLib isn't enough and place there additional classes u need. Use the multiversionLib as a good template to base on.

## Projects using it

- [Visor and its addons](https://github.com/VisorModStudio/Visor)