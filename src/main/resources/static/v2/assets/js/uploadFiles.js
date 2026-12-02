let manualMode = false;
let savingPhones = false;

const DEFAULT_VARIANT_SELECT_IDS = {
    ram: "manualRamSelect",
    memory: "manualMemorySelect",
    color: "manualColorSelect",
    simCardType: "manualSimCardTypeSelect"
};

const MODEL_VARIANT_FIELDS = ["ram", "memory", "color", "simCardType"];

function isModelIdentityMode() {
    return document.getElementById("identitySourceToggle")?.checked === true;
}

function formatPhoneModelOption(item) {
    const spec = [item.memory, item.ram, item.colors, item.simCardType].filter(Boolean).join(" / ");
    return `${item.displayName || `${item.brand || ""} ${item.model || ""}`.trim()}${spec ? ` (${spec})` : ""}`;
}

function stockNameFromPhoneModel(item) {
    if (!item) return "";
    return [item.brand, item.model].filter(Boolean).join(" ").trim()
        || item.displayName
        || "";
}

function getDefaultPhoneModelOption() {
    const select = document.getElementById("manualPhoneModelSelect");
    const value = select?.tomselect?.getValue();
    return value ? select.tomselect.options[value] : null;
}

function getDefaultPhoneModelName() {
    return stockNameFromPhoneModel(getDefaultPhoneModelOption());
}

function getDefaultVariantSelect(field) {
    const id = DEFAULT_VARIANT_SELECT_IDS[field];
    return id ? document.getElementById(id) : null;
}

function getDefaultVariantValue(field) {
    const select = getDefaultVariantSelect(field);
    return select?.tomselect?.getValue() || "";
}

function getDefaultVariantValues() {
    return MODEL_VARIANT_FIELDS.reduce((values, field) => {
        values[field] = getDefaultVariantValue(field);
        return values;
    }, {});
}

function getPhoneVariantOptions(phoneModel, field) {
    if (!phoneModel) return [];
    if (field === "color") return splitModelOptions(phoneModel.colors);
    return splitModelOptions(phoneModel[field]);
}

function applyDefaultVariants(phone) {
    const defaults = getDefaultVariantValues();
    return {
        ...phone,
        ram: defaults.ram || phone.ram,
        memory: defaults.memory || phone.memory,
        color: defaults.color || phone.color,
        simCardType: defaults.simCardType || phone.simCardType
    };
}

function splitModelOptions(value) {
    if (!value) return [];
    return String(value)
        .split(",")
        .map(item => item.trim())
        .filter(Boolean);
}

function findMatchingOption(options, currentValue) {
    if (!currentValue) return "";
    const normalizedCurrent = String(currentValue).trim().toLowerCase();
    const currentDigits = String(currentValue).replace(/\D/g, "");

    return options.find(option => option.toLowerCase() === normalizedCurrent)
        || options.find(option => currentDigits && option.replace(/\D/g, "") === currentDigits)
        || "";
}

async function getPhoneModelData(select) {
    const selectEl = resolveSelectElement(select);
    const value = selectEl?.tomselect?.getValue();
    if (!value) return null;

    const cached = selectEl.tomselect.options[value];
    if (cached && (cached.memory || cached.ram || cached.colors || cached.simCardType)) {
        return cached;
    }

    const response = await fetch(`/api/v1/phone-models/${value}`);
    if (!response.ok) return null;

    const model = await response.json();
    const displayName = formatPhoneModelOption(model);
    selectEl.tomselect.addOption({ ...model, displayName });
    return { ...model, displayName };
}

function resolveSelectElement(select) {
    if (!select) return null;
    if (typeof select === "string") return document.querySelector(select);
    if (select.input) return select.input;
    return select;
}

function initPhoneModelSelect(select, selectedValue = null) {
    const selectEl = resolveSelectElement(select);
    if (!selectEl || selectEl.tomselect) return selectEl?.tomselect || null;

    const ts = new TomSelect(selectEl, {
        valueField: "technicalId",
        labelField: "displayName",
        searchField: ["displayName", "brand", "model", "memory", "ram", "colors"],
        maxOptions: 20,
        preload: true,
        placeholder: "Wybierz model z bazy",
        load: function(query, callback) {
            fetch(`/api/v1/phone-models?search=${encodeURIComponent(query || "")}&size=20`)
                .then(response => response.json())
                .then(json => callback((json.content || []).map(item => ({
                    ...item,
                    displayName: formatPhoneModelOption(item)
                }))))
                .catch(() => callback());
        },
        render: {
            option: function(item, escape) {
                return `<div>
                    <span><b>${escape(item.brand || "")}</b> ${escape(item.model || "")}</span><br>
                    <small class="grey-text">${escape([item.memory, item.ram, item.colors, item.simCardType].filter(Boolean).join(" / "))}</small>
                </div>`;
            },
            item: function(item, escape) {
                return `<div>${escape(item.displayName || formatPhoneModelOption(item))}</div>`;
            }
        }
    });

    if (selectedValue) {
        fetch(`/api/v1/phone-models/${selectedValue}`)
            .then(response => response.ok ? response.json() : null)
            .then(model => {
                if (!model) return;
                ts.addOption({ ...model, displayName: formatPhoneModelOption(model) });
                ts.setValue(selectedValue, true);
                const block = selectEl.closest(".scan-item");
                if (block) {
                    updateVariantSelectsForBlock(block);
                }
            })
            .catch(() => {});
    }

    ts.on("change", () => {
        const block = selectEl.closest(".scan-item");
        if (block) {
            updateVariantSelectsForBlock(block);
        }
        if (selectEl.id === "manualPhoneModelSelect") {
            syncNameFromDefaultModel();
            updateDefaultVariantSelectsForModel()
                .then(syncDefaultModelToBlocks)
                .catch(() => syncDefaultModelToBlocks());
        }
    });

    return ts;
}

function initPhoneModelSelects(container = document) {
    container.querySelectorAll(".phone-model-select").forEach(select => {
        initPhoneModelSelect(select, select.dataset.currentValue || null);
    });
}

function selectedDefaultPhoneModel() {
    const select = document.getElementById("manualPhoneModelSelect");
    return isModelIdentityMode()
        ? select?.tomselect?.getValue() || ""
        : "";
}

function initDefaultVariantSelects() {
    MODEL_VARIANT_FIELDS.forEach(field => {
        const select = getDefaultVariantSelect(field);
        const ts = initVariantSelect(select, select?.dataset.placeholder || "Wybierz");

        ts?.on("change", () => {
            syncDefaultVariantsToBlocks();
        });
    });
}

function clearDefaultVariantSelects() {
    MODEL_VARIANT_FIELDS.forEach(field => {
        const select = getDefaultVariantSelect(field);
        const ts = select?.tomselect;
        if (!ts) return;
        ts.clear(true);
        ts.clearOptions();
        ts.refreshOptions(false);
    });
}

async function updateDefaultVariantSelectsForModel() {
    if (!isModelIdentityMode()) {
        clearDefaultVariantSelects();
        return;
    }

    const phoneModel = await getPhoneModelData(document.getElementById("manualPhoneModelSelect"));
    if (!phoneModel) {
        clearDefaultVariantSelects();
        syncDefaultVariantsToBlocks();
        return;
    }

    MODEL_VARIANT_FIELDS.forEach(field => {
        const select = getDefaultVariantSelect(field);
        setVariantOptions(
            select,
            getPhoneVariantOptions(phoneModel, field),
            select?.tomselect?.getValue() || ""
        );
    });

    syncDefaultVariantsToBlocks();
}

function syncNameFromDefaultModel() {
    if (!isModelIdentityMode()) return;

    const name = getDefaultPhoneModelName();
    document.getElementById("manualName").value = name;
    document.querySelectorAll(".scan-item [data-field='name']").forEach(input => {
        input.value = name;
        input.readOnly = true;
    });
    UI.updateTextFields();
}

function updateIdentitySourceState() {
    const modelMode = isModelIdentityMode();
    const nameInput = document.getElementById("manualName");
    const nameWrapper = document.getElementById("manualNameWrapper");
    const modelWrapper = document.getElementById("manualPhoneModelWrapper");
    const variantWrapper = document.getElementById("manualVariantWrapper");
    const modelSelect = document.getElementById("manualPhoneModelSelect")?.tomselect;

    nameInput.readOnly = modelMode;
    nameWrapper.classList.toggle("hide", modelMode);
    modelWrapper.classList.toggle("hide", !modelMode);
    variantWrapper?.classList.toggle("hide", !modelMode);

    if (modelMode) {
        modelSelect?.enable();
        syncNameFromDefaultModel();
        updateDefaultVariantSelectsForModel().catch(() => {});
    } else {
        modelSelect?.clear(true);
        modelSelect?.disable();
        clearDefaultVariantSelects();
        nameInput.readOnly = false;
    }

    MODEL_VARIANT_FIELDS.forEach(field => {
        const ts = getDefaultVariantSelect(field)?.tomselect;
        if (modelMode) {
            ts?.enable();
        } else {
            ts?.disable();
        }
    });

    document.querySelectorAll(".scan-item").forEach(block => {
        const row = block.querySelector(".phone-model-row");
        const name = block.querySelector("[data-field='name']");
        const phoneModelSelect = block.querySelector(".phone-model-select")?.tomselect;

        row?.classList.toggle("hide", !modelMode);
        if (name) {
            name.readOnly = modelMode;
            if (modelMode) {
                name.value = getDefaultPhoneModelName();
            }
        }

        if (modelMode) {
            phoneModelSelect?.enable();
        } else {
            phoneModelSelect?.clear(true);
            phoneModelSelect?.disable();
        }
    });
    UI.updateTextFields();
}

function syncDefaultModelToBlocks() {
    if (!isModelIdentityMode()) return;
    const selected = selectedDefaultPhoneModel();
    const defaults = getDefaultVariantValues();

    document.querySelectorAll(".scan-item .phone-model-select").forEach(select => {
        if (!select.tomselect || !selected) return;
        select.tomselect.setValue(selected, true);
        updateVariantSelectsForBlock(select.closest(".scan-item"), defaults);
    });
}

function syncDefaultVariantsToBlocks() {
    if (!isModelIdentityMode()) return;
    const defaults = getDefaultVariantValues();

    document.querySelectorAll(".scan-item").forEach(block => {
        updateVariantSelectsForBlock(block, defaults);
    });
}

function validateIdentitySource() {
    if (isModelIdentityMode()) {
        if (!selectedDefaultPhoneModel()) {
            UI.toast({ html: "Wybierz model z bazy albo przełącz na ręczną nazwę", classes: "red" });
            return false;
        }
        syncNameFromDefaultModel();
        return true;
    }

    if (!document.getElementById("manualName").value.trim()) {
        UI.toast({ html: "Podaj nazwę albo przełącz na model z bazy", classes: "red" });
        return false;
    }

    return true;
}

function initVariantSelect(select, placeholder) {
    if (!select) return null;
    if (select.tomselect) return select.tomselect;

    return new TomSelect(select, {
        create: false,
        allowEmptyOption: true,
        placeholder,
        dropdownParent: "body"
    });
}

function setVariantOptions(select, options, currentValue) {
    if (!select) return;

    const ts = initVariantSelect(select, select.dataset.placeholder || "Wybierz");
    const uniqueOptions = [...new Set(options.filter(Boolean))];
    const matchedValue = findMatchingOption(uniqueOptions, currentValue);
    const valueToSelect = matchedValue || (uniqueOptions.length === 1 ? uniqueOptions[0] : "");

    ts.clear(true);
    ts.clearOptions();
    uniqueOptions.forEach(option => ts.addOption({ value: option, text: option }));
    ts.refreshOptions(false);

    if (valueToSelect) {
        ts.setValue(valueToSelect, true);
    }
}

async function updateVariantSelectsForBlock(block, preferredValues = {}) {
    const modelSelect = block.querySelector(".phone-model-select");
    const phoneModel = await getPhoneModelData(modelSelect);
    if (!phoneModel) return;

    const memorySelect = block.querySelector(".memory-select");
    const ramSelect = block.querySelector(".ram-select");
    const colorSelect = block.querySelector(".color-select");
    const simCardTypeSelect = block.querySelector(".sim-card-type-select");

    setVariantOptions(
        memorySelect,
        getPhoneVariantOptions(phoneModel, "memory"),
        preferredValues.memory || memorySelect?.tomselect?.getValue() || memorySelect?.dataset.currentValue || ""
    );
    setVariantOptions(
        ramSelect,
        getPhoneVariantOptions(phoneModel, "ram"),
        preferredValues.ram || ramSelect?.tomselect?.getValue() || ramSelect?.dataset.currentValue || ""
    );
    setVariantOptions(
        colorSelect,
        getPhoneVariantOptions(phoneModel, "color"),
        preferredValues.color || colorSelect?.tomselect?.getValue() || colorSelect?.dataset.currentValue || ""
    );
    setVariantOptions(
        simCardTypeSelect,
        getPhoneVariantOptions(phoneModel, "simCardType"),
        preferredValues.simCardType || simCardTypeSelect?.tomselect?.getValue() || simCardTypeSelect?.dataset.currentValue || ""
    );
}

function initVariantSelects(container = document) {
    container.querySelectorAll(".memory-select").forEach(select => initVariantSelect(select, "Wybierz pamięć"));
    container.querySelectorAll(".ram-select").forEach(select => initVariantSelect(select, "Wybierz RAM"));
    container.querySelectorAll(".color-select").forEach(select => initVariantSelect(select, "Wybierz kolor"));
    container.querySelectorAll(".sim-card-type-select").forEach(select => initVariantSelect(select, "Wybierz SIM"));
    container.querySelectorAll(".scan-item").forEach(block => updateVariantSelectsForBlock(block));
}

document.getElementById("manualToggle")
    ?.addEventListener("change", e => {
        manualMode = e.target.checked;
        switchMode();
    });

function switchMode() {
    const dropArea = document.getElementById("dropArea");
    const scanResults = document.getElementById("scanResultsContainer");

    scanResults.innerHTML = "";

    if (manualMode) {
        dropArea.style.display = "none";
        renderManualContainer();
    } else {
        dropArea.style.display = "block";
    }
}
function renderManualContainer() {
    const container = document.getElementById("scanResultsContainer");

    container.innerHTML = `
        <div class="panel">
            <div class="panel-body">
                <h5 class="blue-text text-darken-2">Dodawanie manualne</h5>

                <div id="manualPhones"></div>

                <div style="margin-top:20px">
                    <button class="button grey" id="addManualPhoneBtn">
                        <i class="ui-icon left">add</i>
                        Dodaj telefon
                    </button>
                </div>
            </div>
            <div class="panel-actions right-align">
                <button class="button blue darken-2" id="savePhonesBtn">
                    Zapisz telefony
                </button>
            </div>
        </div>
    `;

    document
        .getElementById("addManualPhoneBtn")
        .addEventListener("click", addManualPhone);

    document
        .getElementById("savePhonesBtn")
        .addEventListener("click", sendFinalPhones);

    addManualPhone(); // pierwszy kafelek
}

function addManualPhone() {
    const wrapper = document.getElementById("manualPhones");
    const index = wrapper.children.length + 1;
    const defaultVariants = getDefaultVariantValues();

    const block = document.createElement("div");
    block.className = "scan-item elevation";
    block.style = "padding:16px; border-radius:8px; margin-top:20px;";

    block.innerHTML = `
    <div style="position: relative;">
        <button
            type="button"
            class="button-quiet red-text remove-phone-btn"
            style="position:absolute; top:0; right:0;"
            title="Usuń telefon">
            <i class="ui-icon">close</i>
        </button>

        <h6 class="phone-title">Telefon #${index}</h6>


        <div class="form-grid">
            <div class="field grid-cell span-s-12 span-m-4">
                <input type="text"
                       data-field="name" maxlength="255" required
                       value="${document.getElementById("manualName").value}">
                <label class="active">Nazwa</label>
            </div>


            <div class="field grid-cell span-s-12 span-m-4">
                <input type="text" data-field="model" maxlength="255">
                <label>Model</label>
            </div>

            <div class="field grid-cell span-s-12 span-m-4">
                <input type="text" data-field="imei" maxlength="255">
                <label>IMEI</label>
            </div>
        </div>

        <div class="form-grid phone-model-row ${isModelIdentityMode() ? "" : "hide"}">
            <div class="field grid-cell span-s-12">
                <select data-field="phoneModelTechnicalId"
                        class="phone-model-select"
                        data-current-value="${selectedDefaultPhoneModel()}"></select>
                <label class="active">Model z bazy</label>
            </div>
        </div>

        <div class="form-grid">
            <div class="field grid-cell span-s-12 span-m-3">
                <select data-field="ram"
                        class="ram-select"
                        data-current-value="${defaultVariants.ram || ""}"
                        data-placeholder="Wybierz RAM"></select>
                <label class="active">RAM</label>
            </div>

            <div class="field grid-cell span-s-12 span-m-3">
                <select data-field="memory"
                        class="memory-select"
                        data-current-value="${defaultVariants.memory || ""}"
                        data-placeholder="Wybierz pamięć"></select>
                <label class="active">Pamięć</label>
            </div>

            <div class="field grid-cell span-s-12 span-m-3">
                <select data-field="color"
                        class="color-select"
                        data-current-value="${defaultVariants.color || ""}"
                        data-placeholder="Wybierz kolor"></select>
                <label class="active">Kolor</label>
            </div>

            <div class="field grid-cell span-s-12 span-m-3">
                <select data-field="simCardType"
                        class="sim-card-type-select"
                        data-current-value="${defaultVariants.simCardType || ""}"
                        data-placeholder="Wybierz SIM"></select>
                <label class="active">SIM</label>
            </div>
        </div>

        <div class="form-grid">
            <div class="field grid-cell span-s-12 span-m-4">
                <input type="text" data-field="source" maxlength="255"
                       value="${document.getElementById("manualSource").value}">
                <label class="active">Pochodzenie</label>
            </div>

            <div class="field grid-cell span-s-12 span-m-3">
                <input type="number" data-field="initialPrice" min="0" step="0.01" required
                       value="${document.getElementById("manualInitialPrice").value}">
                <label class="active">Cena zakupu</label>
            </div>

            <div class="field grid-cell span-s-12 span-m-3">
                <input type="number" data-field="sellingPrice" min="0" step="0.01" required
                       value="${document.getElementById("manualSellingPrice").value}">
                <label class="active">Cena sprzedaży</label>
            </div>

            <div class="field grid-cell span-s-12 span-m-2">
                <select data-field="purchaseType" class="purchase-type-select">
                    <option value="CASH">Gotówka</option>
                    <option value="VAT_23">Faktura VAT (23%)</option>
                    <option value="VAT_EXEMPT">Faktura marża (ZW)</option>
                </select>
                <label class="active">Forma zakupu</label>
            </div>
        </div>
<div class="form-grid">
    <div class="field grid-cell span-s-12">
        <textarea
            class="text-area"
            data-field="description" maxlength="255">${document.getElementById("manualDescription").value}</textarea>
        <label class="active">Uwagi</label>
    </div>

    <div class="grid-cell span-s-12 span-m-4">
        <div class="switch">
            <label>
                Nowy
                <input
                    type="checkbox"
                    data-field="used"
                    ${document.getElementById("manualUsed").checked ? "checked" : ""}
                >
                <span class="lever"></span>
                Używany
            </label>
        </div>
    </div>

    <div class="grid-cell span-s-12 span-m-4">
        <div class="switch">
            <label>
                Sprawny
                <input
                    type="checkbox"
                    data-field="damaged"
                    ${document.getElementById("manualDamaged").checked ? "checked" : ""}
                >
                <span class="lever"></span>
                Uszkodzony
            </label>
        </div>
    </div>

    <div class="field grid-cell span-s-12 span-m-4 hide battery-condition-wrapper">
        <input
            type="number"
            min="0"
            max="100"
            step="1"
            data-field="batteryCondition"
            value="${document.getElementById("manualBatteryCondition").value || ""}"
        >
        <label class="active">Kondycja baterii (%)</label>
    </div>
</div>

    `;

    wrapper.appendChild(block);
    initPhoneModelSelects(block);
    initVariantSelects(block);
    updateIdentitySourceState();
    syncDefaultModelToBlocks();
    syncDefaultVariantsToBlocks();

    block.querySelector(".remove-phone-btn")
        .addEventListener("click", () => {
            block.remove();
            renumberManualPhones();
        });


    ["input", "change"].forEach(evt => {
        block.addEventListener(evt, () => updateBatteryVisibilityForBlock(block));
    });

    updateBatteryVisibilityForBlock(block);


    const selectEl = block.querySelector(".purchase-type-select");

    const ts = new TomSelect(selectEl, {
        create: false
    });

    selectEl.tomselect = ts;

    UI.updateTextFields();
}

function renumberManualPhones() {
    const blocks = document.querySelectorAll("#manualPhones .scan-item");

    blocks.forEach((block, index) => {
        const title = block.querySelector(".phone-title");
        if (title) {
            title.textContent = `Telefon #${index + 1}`;
        }
    });
}
async function sendFinalPhones() {
    if (savingPhones) return;
    const phoneBlocks = document.querySelectorAll("#scanResultsContainer .scan-item");
    if (!phoneBlocks.length) return;
    const controls = [...phoneBlocks].flatMap(block => [...block.querySelectorAll('[data-field]')]);
    if (!FormFeedback.validate(controls)) return;
    const resultList = [];
    let missingPhoneModel = false;
    let missingName = false;

    phoneBlocks.forEach(block => {
        const fields = block.querySelectorAll("[data-field]");
        const phone = {};

        fields.forEach(el => {
            const key = el.getAttribute("data-field");

            // checkbox
            if (el.type === "checkbox") {
                phone[key] = el.checked;
                return;
            }

            // select TomSelect
            if (el.tagName === "SELECT" && el.tomselect) {
                phone[key] = el.tomselect.getValue() || null;
                return;
            }

            // battery
            if (key === "batteryCondition") {
                phone[key] = el.value === "" ? null : Number(el.value);
                return;
            }

            // reszta
            phone[key] = el.value === "" ? null : el.value;
        });

        if (isModelIdentityMode()) {
            phone.phoneModelTechnicalId = phone.phoneModelTechnicalId || selectedDefaultPhoneModel();
            phone.name = getDefaultPhoneModelName();
        } else {
            phone.phoneModelTechnicalId = null;
        }

        if (isModelIdentityMode() && !phone.phoneModelTechnicalId) {
            missingPhoneModel = true;
            block.classList.add("red", "lighten-5");
        } else if (!phone.name) {
            missingName = true;
            block.classList.add("red", "lighten-5");
        } else {
            block.classList.remove("red", "lighten-5");
        }

        resultList.push(phone);
    });

    if (missingPhoneModel) {
        UI.toast({ html: "Wybierz model z bazy dla każdego telefonu", classes: "red" });
        return;
    }
    if (missingName) {
        UI.toast({ html: "Podaj nazwę dla każdego telefonu", classes: "red" });
        return;
    }

    const saveButton = document.getElementById("savePhonesBtn");
    savingPhones = true;
    if (saveButton) saveButton.disabled = true;
    try {
        const response = await fetch("/api/v1/phones", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify(resultList)
        });
        if (!response.ok) return;
    } catch (err) {
        console.error(err);
        UI.toast({ html: "Błąd zapisu", classes: "red" });
        return;
    } finally {
        savingPhones = false;
        if (saveButton) saveButton.disabled = false;
    }

    resetSavedPhoneInputs();
    UI.toast({ html: "Telefony zapisane!", classes: "green" });
    if (typeof refreshStockListPreservingState === "function") {
        await refreshStockListPreservingState();
    }
}

function resetSavedPhoneInputs() {
    ["scanResultsContainer", "addBulkModal"].forEach(id => {
        const el = document.getElementById(id);
        if (el) UI.Dialog.getInstance(el)?.close();
    });
    const container = document.getElementById("scanResultsContainer");
    container.querySelectorAll("select").forEach(select => select.tomselect?.destroy());
    container.replaceChildren();
    manualMode = false;
    const toggle = document.getElementById("manualToggle");
    if (toggle) toggle.checked = false;
    document.getElementById("dropArea").style.display = "block";
    document.dispatchEvent(new Event("phones-saved"));
}


function initPhoneUpload() {
    const dropArea = document.getElementById("dropArea");
    const fileInput = document.getElementById("fileInput");
    const addBtn = document.getElementById("addBulkBtn");
    let selectedFiles = [];

    const modals = document.querySelectorAll(".dialog");
    modals.forEach(modal => {
        if (!UI.Dialog.getInstance(modal)) UI.Dialog.init(modal);
    });

    dropArea.addEventListener("click", () => fileInput.click());
    fileInput.addEventListener("change", e => addFiles(e.target.files));

    dropArea.addEventListener("dragover", e => {
        e.preventDefault();
        dropArea.classList.add("hover");
    });
    dropArea.addEventListener("dragleave", () => dropArea.classList.remove("hover"));
    dropArea.addEventListener("drop", e => {
        e.preventDefault();
        dropArea.classList.remove("hover");
        addFiles(e.dataTransfer.files);
    });

    function addFiles(files) {
        for (let f of files) selectedFiles.push(f);
        updateDropArea();
    }

    function updateDropArea() {
        // Keep the file input connected, together with its existing handlers.
        const message = dropArea.querySelector("p");
        if (message) message.textContent = selectedFiles.length === 0
            ? "Przeciągnij zdjęcia tutaj lub kliknij, aby wybrać z dysku"
            : `${selectedFiles.length} plików wybranych. Kliknij, aby dodać więcej`;
    }

    document.addEventListener("phones-saved", () => {
        selectedFiles = [];
        fileInput.value = "";
        updateDropArea();
    });

    // === WYSYŁANIE ===
    addBtn.addEventListener("click", async () => {
        if (!validateIdentitySource()) {
            return;
        }

        try {
            await updateDefaultVariantSelectsForModel();
        } catch (err) {
            console.error(err);
            UI.toast({ html: "Nie udało się pobrać parametrów modelu", classes: "red" });
            return;
        }

        if (!selectedFiles.length) {
            FormFeedback.alert('Dodaj co najmniej jedno zdjęcie.');
            return;
        }
        showProgressLoader();

        const totalSteps = selectedFiles.length * 2;
        let currentStep = 0;
        try {
            console.log("Kliknięto Dodaj");

            const formData = new FormData();
            formData.append("name", document.getElementById("manualName").value);
            if (isModelIdentityMode()) {
                formData.append("phoneModelTechnicalId", selectedDefaultPhoneModel());
            }
            formData.append("initialPrice", document.getElementById("manualInitialPrice").value);
            formData.append("sellingPrice", document.getElementById("manualSellingPrice").value);
            formData.append("source", document.getElementById("manualSource").value);
            formData.append("purchaseType", document.getElementById("manualPurchaseType").value);
            formData.append(
                "used",
                document.getElementById("manualUsed")?.checked ?? false
            );
            formData.append(
                "damaged",
                document.getElementById("manualDamaged")?.checked ?? false
            );
            formData.append("batteryCondition", document.getElementById("manualBatteryCondition").value);
            formData.append("description", document.getElementById("manualDescription").value);


            for (const originalFile of selectedFiles) {

                let file = originalFile;

                if (
                    file.type === "image/heic" ||
                    file.type === "image/heif" ||
                    file.name.toLowerCase().endsWith(".heic") ||
                    file.name.toLowerCase().endsWith(".heif")
                ) {

                    setProgressTarget(
                        Math.round((currentStep / totalSteps) * 100),
                        `Konwersja HEIC: ${file.name}`
                    );

                    console.log("Konwersja HEIC:", file.name);

                    await nextFrame();

                    file = await convertHeicToJpeg(file);
                    currentStep++;
                }

                const percent = Math.min(
                    100,
                    Math.round((currentStep / totalSteps) * 100)
                );

                setProgressTarget(
                    percent,
                    `Przetwarzanie: ${file.name}`
                );

                await nextFrame(); // też warto przed canvas

                const compressed = await compressImage(file, {
                    maxWidth: 1600,
                    quality: 0.65,
                    binary: true
                });

                formData.append("photos", compressed);
                currentStep++;
            }

            setProgressTarget(90, "Serwer przetwarza dane…");
            await nextFrame();

            // 🔹 Wysłanie do backendu
            const response = await fetch("/api/v1/phones", {
                method: "POST",
                body: formData
            });

            console.log("HTTP status:", response.status);

            if (!response.ok) {
                return; // Szczegóły błędu wyświetla wspólny mechanizm obsługi odpowiedzi.
            }

            const data = await response.json();

            setProgressTarget(100, "Gotowe 🎉");

            handleDuplicatePhones(selectedFiles.length, data);

            renderPhoneResults(data);

            document.querySelectorAll(".scan-item").forEach(block => {
                ["input", "change"].forEach(evt => {
                    block.addEventListener(evt, () => updateBatteryVisibilityForBlock(block));
                });

                updateBatteryVisibilityForBlock(block);
            });


        } catch (err) {
            console.error("ERROR:", err);
            UI.toast({ html: "Błąd podczas przetwarzania", classes: "red" });

        } finally {
            hideProgressLoader();
        }
    });

    function handleDuplicatePhones(sentCount, receivedPhones) {
        const receivedCount = receivedPhones.length;

        if (!hasDuplicates(sentCount, receivedCount)) {
            return;
        }

        const duplicatesCount = sentCount - receivedCount;
        const message = buildDuplicatesMessage(sentCount, receivedCount, duplicatesCount);

        openDuplicatesModal(message);
    }

    function hasDuplicates(sentCount, receivedCount) {
        return receivedCount < sentCount;
    }

    function buildDuplicatesMessage(sent, received, duplicates) {
        const wasWere = duplicates === 1 ? "był" : "były";
        const phonePhones = duplicates === 1 ? "telefon" : "telefony";
        const omitted = duplicates === 1 ? "został pominięty" : "zostały pominięte";

        return `
        Wysłanych zdjęć: <strong>${sent}</strong> <br>
        Dodanych telefonów: <strong>${received}</strong>
        <br><br>
        Pominiętych telefonów: <strong>${duplicates}</strong> - powtórzone zdjęcia lub widniejące w bazie jako DOSTĘPNE lub WPROWADZONE.
    `;
    }

    function openDuplicatesModal(htmlMessage) {
        const textEl = document.getElementById("duplicatesModalText");
        const modalEl = document.getElementById("duplicatesModal");

        textEl.innerHTML = htmlMessage;

        let instance = UI.Dialog.getInstance(modalEl);
        if (!instance) {
            instance = UI.Dialog.init(modalEl);
        }

        instance.open();
    }


    // === WYŚWIETLANIE WYNIKÓW ===
    function renderPhoneResults(phones) {

        if(phones.length === 0) {
            return;
        }

        const container = document.getElementById("scanResultsContainer");
        container.innerHTML = "";

        const card = document.createElement("div");
        card.className = "panel";

        const content = document.createElement("div");
        content.className = "panel-body";

        let html = `<h5 class="blue-text text-darken-2">Wynik skanowania</h5>`;

        phones.forEach((scannedPhone, i) => {
            const p = applyDefaultVariants(scannedPhone);

            html += `
        <div class="scan-item elevation" data-phone-index="${i}" style="padding: 16px; border-radius: 8px; margin-top: 20px;">
            <h6>Telefon #${i + 1}</h6>

            <!-- Nazwa, Model, IMEI -->
            <div class="form-grid">
                <div class="field grid-cell span-s-12 span-m-4">
                    <input type="text" value="${p.name || ''}" data-field="name" maxlength="255" required>
                    <label class="active">Nazwa</label>
                </div>

                <div class="field grid-cell span-s-12 span-m-4">
                    <input type="text" value="${p.model || ''}" data-field="model" maxlength="255">
                    <label class="active">Model</label>
                </div>

                <div class="field grid-cell span-s-12 span-m-4">
                    <input type="text" value="${p.imei || ''}" data-field="imei" maxlength="255">
                    <label class="active">IMEI</label>
                </div>
            </div>

            <div class="form-grid phone-model-row ${isModelIdentityMode() ? "" : "hide"}">
                <div class="field grid-cell span-s-12">
                    <select data-field="phoneModelTechnicalId"
                            class="phone-model-select"
                            data-current-value="${p.phoneModelTechnicalId || selectedDefaultPhoneModel()}"></select>
                    <label class="active">Model z bazy</label>
                </div>
            </div>

            <!-- RAM, Memory, Color -->
            <div class="form-grid">
                <div class="field grid-cell span-s-12 span-m-3">
                    <select data-field="ram"
                            class="ram-select"
                            data-current-value="${p.ram || ''}"
                            data-placeholder="Wybierz RAM"></select>
                    <label class="active">RAM</label>
                </div>

                <div class="field grid-cell span-s-12 span-m-3">
                    <select data-field="memory"
                            class="memory-select"
                            data-current-value="${p.memory || ''}"
                            data-placeholder="Wybierz pamięć"></select>
                    <label class="active">Pamięć</label>
                </div>

                <div class="field grid-cell span-s-12 span-m-3">
                    <select data-field="color"
                            class="color-select"
                            data-current-value="${p.color || ''}"
                            data-placeholder="Wybierz kolor"></select>
                    <label class="active">Kolor</label>
                </div>

                <div class="field grid-cell span-s-12 span-m-3">
                    <select data-field="simCardType"
                            class="sim-card-type-select"
                            data-current-value="${p.simCardType || ''}"
                            data-placeholder="Wybierz SIM"></select>
                    <label class="active">SIM</label>
                </div>
            </div>

            <!-- Source, InitialPrice, SellingPrice -->
            <div class="form-grid">
                <div class="field grid-cell span-s-12 span-m-4">
                    <input type="text" value="${p.source || ''}" data-field="source" maxlength="255">
                    <label class="active">Pochodzenie</label>
                </div>

                <div class="field grid-cell span-s-12 span-m-3">
                    <input type="number" value="${p.initialPrice || ''}" data-field="initialPrice" min="0" step="0.01" required>
                    <label class="active">Cena zakupu</label>
                </div>

                <div class="field grid-cell span-s-12 span-m-3">
                    <input type="number" value="${p.sellingPrice || ''}" data-field="sellingPrice" min="0" step="0.01" required>
                    <label class="active">Cena sprzedaży</label>
                </div>


            <div class="field grid-cell span-s-12 span-m-2">
                <select
                    id="purchaseType-${i}"
                    name="purchaseType"
                    data-field="purchaseType"
                    data-current-value="${p.purchaseType || ''}"
                    class="purchase-type-select">
                    <option value="">Wybierz</option>
                    <option value="CASH">Gotówka</option>
                    <option value="VAT_23">Faktura VAT (23%)</option>
                    <option value="VAT_EXEMPT">Faktura marża (ZW)</option>
                </select>
                <label for="purchaseType-${i}" class="active">Forma zakupu</label>
            </div>


            </div>
            <!-- UŻYWANY / UWAGI / BATERIA -->
            <div class="form-grid">

                <div class="field grid-cell span-s-12">
                    <textarea
                        class="text-area"
                        data-field="description" maxlength="255">${p.description || ""}</textarea>
                    <label class="active">Uwagi</label>
                </div>

                <div class="grid-cell span-s-12 span-m-4">
                    <div class="switch">
                        <label>
                            Nowy
                            <input
                                type="checkbox"
                                data-field="used"
                                ${p.used ? "checked" : ""}>
                            <span class="lever"></span>
                            Używany
                        </label>
                    </div>
                </div>

                <div class="grid-cell span-s-12 span-m-4">
                    <div class="switch">
                        <label>
                            Sprawny
                            <input
                                type="checkbox"
                                data-field="damaged"
                                ${p.damaged ? "checked" : ""}>
                            <span class="lever"></span>
                            Uszkodzony
                        </label>
                    </div>
                </div>

                <div class="field grid-cell span-s-12 span-m-4 hide battery-condition-wrapper">
                    <input
                        type="number"
                        min="0"
                        max="100"
                        step="1"
                        data-field="batteryCondition"
                        value="${p.batteryCondition ?? ""}">
                    <label class="active">Kondycja baterii (%)</label>
                </div>

            </div>

        </div>`;
        });

        html += `
        <div class="panel-actions right-align">
            <button class="button blue darken-2" id="savePhonesBtn">Dodaj</button>
        </div>
    `;

        content.innerHTML = html;
        card.appendChild(content);
        container.appendChild(card);

        // === TomSelect: forma zakupu (wyniki skanowania) ===
        const purchaseTypeSelects = container.querySelectorAll(".purchase-type-select");

        purchaseTypeSelects.forEach(select => {
            // zabezpieczenie przed podwójną inicjalizacją
            if (select.tomselect) return;

            const ts = new TomSelect(select, {
                create: false,
                allowEmptyOption: true,
                placeholder: "Wybierz",
                dropdownParent: "body"
            });

            // ✅ ustawienie wartości z response (p.purchaseType)
            const value = select.dataset.currentValue;
            if (value) {
                ts.setValue(value, true);
            }
        });

        initPhoneModelSelects(container);
        initVariantSelects(container);
        updateIdentitySourceState();
        syncDefaultModelToBlocks();
        syncDefaultVariantsToBlocks();


        UI.updateTextFields();

        // === warunkowa bateria (scan results) ===
        document.querySelectorAll(".scan-item").forEach(block => {
            ["input", "change"].forEach(evt => {
                block.addEventListener(evt, () =>
                    updateBatteryVisibilityForBlock(block)
                );
            });

            updateBatteryVisibilityForBlock(block);
        });


        document.getElementById("savePhonesBtn")
            .addEventListener("click", sendFinalPhones);

    }
}
document.addEventListener("DOMContentLoaded", initPhoneUpload);

function compressImage(file, options = {}) {
    const {
        maxWidth = 1600,
        quality = 0.75
    } = options;

    return new Promise((resolve, reject) => {
        const img = new Image();
        const reader = new FileReader();

        reader.onload = e => img.src = e.target.result;
        reader.onerror = reject;

        img.onload = () => {
            let { width, height } = img;

            // 🔹 rozsądny resize (nie za agresywny)
            if (width > maxWidth) {
                const scale = maxWidth / width;
                width = maxWidth;
                height = Math.round(height * scale);
            }

            const canvas = document.createElement("canvas");
            canvas.width = width;
            canvas.height = height;

            const ctx = canvas.getContext("2d", {
                willReadFrequently: true
            });

            ctx.drawImage(img, 0, 0, width, height);

            // 🔹 grayscale + contrast
            const imageData = ctx.getImageData(0, 0, width, height);
            const data = imageData.data;

            // 1️⃣ grayscale
            for (let i = 0; i < data.length; i += 4) {
                const gray =
                    data[i] * 0.299 +
                    data[i + 1] * 0.587 +
                    data[i + 2] * 0.114;

                data[i] = data[i + 1] = data[i + 2] = gray;
            }

            // 2️⃣ adaptive contrast stretch
            let min = 255, max = 0;
            for (let i = 0; i < data.length; i += 4) {
                min = Math.min(min, data[i]);
                max = Math.max(max, data[i]);
            }

            const range = max - min || 1;
            for (let i = 0; i < data.length; i += 4) {
                const v = ((data[i] - min) / range) * 255;
                data[i] = data[i + 1] = data[i + 2] = v;
            }

            ctx.putImageData(imageData, 0, 0);

            // 3️⃣ lekkie wyostrzenie (unsharp mask)
            ctx.globalAlpha = 0.3;
            ctx.filter = "blur(1px)";
            ctx.drawImage(canvas, 0, 0);
            ctx.globalAlpha = 1.0;
            ctx.filter = "none";

            canvas.toBlob(
                blob => {
                    resolve(new File([blob], file.name.replace(/\.\w+$/, ".jpg"), {
                        type: "image/jpeg"
                    }));
                },
                "image/jpeg",
                quality
            );
        };

        reader.readAsDataURL(file);
    });
}

async function convertHeicToJpeg(file) {
    let convertedBlob = await heic2any({
        blob: file,
        toType: "image/jpeg",
        quality: 0.8
    });

    if (Array.isArray(convertedBlob)) {
        convertedBlob = convertedBlob[0];
    }

    return new File(
        [convertedBlob],
        file.name.replace(/\.(heic|heif)$/i, ".jpg"),
        { type: "image/jpeg" }
    );
}


let progressState = {
    current: 0,
    target: 0,
    running: false
};

function startSmoothProgress() {
    if (progressState.running) return;

    progressState.running = true;

    function tick() {
        if (!progressState.running) return;

        if (progressState.current < progressState.target) {
            progressState.current += Math.max(
                0.3,
                (progressState.target - progressState.current) * 0.08
            );

            // 🔥 TU JUŻ TYLKO RYSUJEMY
            document.getElementById("progressBar").style.width =
                Math.floor(progressState.current) + "%";
            document.getElementById("progressPercent").innerText =
                Math.floor(progressState.current) + "%";
        }

        requestAnimationFrame(tick);
    }

    requestAnimationFrame(tick);
}

function stopSmoothProgress() {
    progressState.running = false;
}

function setProgressTarget(percent, text) {
    const clamped = Math.min(percent, 99);

    // 🔥 gwarancja wzrostu
    if (clamped > progressState.target) {
        progressState.target = clamped;
    }

    if (text) {
        document.getElementById("loaderText").innerText = text;
    }

    startSmoothProgress();
}


function showProgressLoader() {
    document.getElementById("loadingOverlay").classList.remove("hide");

    progressState.current = 0;
    progressState.target = 0;

    setProgressTarget(5, "Przygotowanie…");
    startSmoothProgress();
}

function hideProgressLoader() {
    progressState.target = 100;

    setTimeout(() => {
        stopSmoothProgress();
        document.getElementById("loadingOverlay").classList.add("hide");
    }, 400);
}

let purchaseTypeSelect;

document.addEventListener("DOMContentLoaded", () => {
    initPhoneModelSelect(document.getElementById("manualPhoneModelSelect"));
    initDefaultVariantSelects();
    updateIdentitySourceState();

    document.getElementById("identitySourceToggle")?.addEventListener("change", () => {
        updateIdentitySourceState();
        syncDefaultModelToBlocks();
        syncDefaultVariantsToBlocks();
    });

    if (document.getElementById("manualPurchaseType")) {
        purchaseTypeSelect = new TomSelect("#manualPurchaseType", {
            create: false,
            sortField: {
                field: "text",
                direction: "desc"
            }
        });
    }

});


function shouldShowBatteryCondition(name, model, used) {
    const text = `${name} ${model}`.toLowerCase();
    return used && text.includes("iphone");
}

function updateManualBatteryVisibility() {
    const name = document.getElementById("manualName").value || "";
    const model = ""; // w głównym cardzie nie masz modelu
    const used = document.getElementById("manualUsed").checked;

    const wrapper = document.getElementById("manualBatteryConditionWrapper");

    if (shouldShowBatteryCondition(name, model, used)) {
        wrapper.classList.remove("hide");
    } else {
        wrapper.classList.add("hide");
        document.getElementById("manualBatteryCondition").value = "";
    }

    UI.updateTextFields();
}

["manualName", "manualUsed"].forEach(id => {
    document.getElementById(id)?.addEventListener("input", updateManualBatteryVisibility);
    document.getElementById(id)?.addEventListener("change", updateManualBatteryVisibility);
});


function updateBatteryVisibilityForBlock(block) {
    const name = block.querySelector('[data-field="name" maxlength="255" required]')?.value || "";
    const model = block.querySelector('[data-field="model" maxlength="255"]')?.value || "";
    const used = block.querySelector('[data-field="used"]')?.checked;

    const wrapper = block.querySelector(".battery-condition-wrapper");
    const input = block.querySelector('[data-field="batteryCondition"]');

    if (!wrapper) return;

    if (shouldShowBatteryCondition(name, model, used)) {
        wrapper.classList.remove("hide");
    } else {
        wrapper.classList.add("hide");
        if (input) input.value = "";
    }

    UI.updateTextFields();
}

function nextFrame() {
    return new Promise(resolve => requestAnimationFrame(resolve));
}
