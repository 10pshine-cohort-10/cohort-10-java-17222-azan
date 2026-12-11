import api from "./api";

const registerUser = (data) => {
    return api.post("/user/register", data);
};

const loginUser = (data) => {
    return api.post("/user/login", data);
};

const updatePassword = (data) => {
    return api.put("/user/update-pwd", data);
};

const AuthServices = { loginUser, registerUser, updatePassword };

export default AuthServices;
