"""Genera los logros que apuntan cada receta del mod en el libro de recetas de Minecraft.

Una receta se desbloquea cuando el jugador ha tenido alguna vez todos sus materiales. Ejecutar después de añadir o
cambiar recetas: python3 tools/recipe_unlocks.py
"""
import json
import pathlib
import shutil

DATA = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources/data/copperworks"


def ingredients(recipe):
    """Los materiales distintos de una receta: cada uno es un id, una etiqueta (#...) o una lista de opciones."""
    if "key" in recipe:
        found = list(recipe["key"].values())
    elif "ingredients" in recipe:
        found = recipe["ingredients"]
    elif "ingredient" in recipe:
        found = [recipe["ingredient"]]
    else:
        found = [recipe["input"], recipe["material"]]
    unique = []
    for item in found:
        if item not in unique:
            unique.append(item)
    return unique


def main():
    out = DATA / "advancement/recipes"
    shutil.rmtree(out, ignore_errors=True)
    out.mkdir(parents=True)
    for path in sorted((DATA / "recipe").glob("*.json")):
        recipe_id = "copperworks:" + path.stem
        criteria = {"has_the_recipe": {"trigger": "minecraft:recipe_unlocked", "conditions": {"recipe": recipe_id}}}
        requirements = []
        for number, item in enumerate(ingredients(json.loads(path.read_text(encoding="utf-8")))):
            name = f"has_{number}"
            criteria[name] = {"trigger": "minecraft:inventory_changed", "conditions": {"items": [{"items": item}]}}
            requirements.append(["has_the_recipe", name])
        advancement = {"parent": "minecraft:recipes/root", "criteria": criteria, "requirements": requirements,
                       "rewards": {"recipes": [recipe_id]}}
        (out / path.name).write_text(json.dumps(advancement, indent=1) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
