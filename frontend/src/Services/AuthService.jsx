import api from "./api";

const registerUser = (data) => {
    return api.post("/user/register", data);
};

const loginUser = (data) => {
    return api.post("/user/login", data);
};

const updatePassword = (data, config) => {
    return api.put("/user/update-pwd", data, config);
};

const getProfile = () => {
    return api.get("/user/me");
};

const AuthServices = { loginUser, registerUser, updatePassword, getProfile };

export default AuthServices;
